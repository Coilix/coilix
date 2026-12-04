# COILIX-00050: Rejestry obiektów oznaczonych adnotacją

## Cel

Aplikacja i moduły oznaczają obiekt `@Registered`, a obiekt sam trafia do typowanego rejestru, bez ręcznych list. Rejestry działają statycznie, także poza kontekstem (kodeki, makra, testy), a start aplikacji sprawdza je wszystkie z góry. Na rejestrach staną kolejne mechanizmy, w tym operacje i reaktory taśmy CQRS oraz GraphQL (COILIX-00025).

## Stan obecny

- Moduły podłącza `ServiceLoaderModuleLoader` z ręcznych plików `META-INF/services/dev.coilix.context.CoilixModule` (19 plików), a `CoilixModule` to klasa z konstruktorem bez argumentów i `def name`.
- Katalogi komunikatów są wymienione ręcznie w `META-INF/coilix/message-catalogs` (13 plików), czytanych przez `MessageCatalog` i `MessageFilesGenerator`.
- Plugin kompilatora `03_slf4s_plugin` (`coilix-slf4s-plugin`) ma jedną fazę, `@Slf4s`, i działa tylko w modułach z `slf4sModule`.

## Zakres

1. **Plugin `coilix-compiler-plugin`.** `03_slf4s_plugin` staje się `03_compiler_plugin` z fazami `@Slf4s` i `@Registered`, a artefakt `coilix-slf4s-plugin` znika bez okresu przejściowego. Plugin działa w każdym module Scali Coilix. Jar dla IntelliJ, `tooling.md` i przewodnik „first application” dostają nową nazwę.
2. **`@Registered(name = "")`** w `02_annotations`, tylko na obiekcie (na klasie i traicie to błąd kompilacji). Faza pluginu zapisuje dla każdego oznaczonego obiektu plik `META-INF/coilix/registered/<pełna nazwa obiektu>` z jawnym `name`, jeśli podano.
3. **`Registry[E]` w `01_common`:**
   - elementy to oznaczone obiekty, które są typu `E` (obiekt kilku typów trafia do kilku rejestrów), oraz elementy statyczne z `declaredElements`, jak w bulldozerze, np. obiekty spoza kodu kompilowanego z pluginem;
   - `KeyBuilder` rejestru buduje klucz z nazwy klasy (np. `RenamePaint` → `renamePaint`) i ma wzorzec klucza; jawne `name` z adnotacji wygrywa, ale musi spełniać wzorzec;
   - `get`, `getUnsafe`, `all` (posortowane po kluczu), `keys`, `contains`, `keyOf(element)`;
   - `init(context: RegistryContext): IO[Unit]` ładuje rejestr: zbiera elementy, stosuje filtry, sprawdza je i zapamiętuje wynik w jednej `AtomicReference` (metoda z `@SuppressWarnings` i uzasadnieniem);
   - `RegistryContext` to SPI w `common` (`property(path)`, `profiles`, `beans[T]`), które boot implementuje na configu i `ApplicationContext`, więc `common` nie zależy od `config` ani `context`;
   - filtrami są beany `RegistryFilter[E]` (`accepts(key, element)`) pasujące do typu elementu, np. beany zależne od profilu, oraz `loadFilter(context)` do nadpisania w rejestrze; filtry działają przed sprawdzeniem duplikatów;
   - dostęp statyczny przed `init` (np. test kodeka bez kontekstu) ładuje rejestr z pustym `RegistryContext`, bez filtrów.
4. **Błędy rejestru** jako `RegistryError` z katalogu komunikatów `common`: duplikat klucza, klucz niezgodny ze wzorcem, obiekt innego typu niż `E`. `init` zbiera wszystkie problemy naraz. Plik wskazujący nieistniejący obiekt (pozostałość kompilacji przyrostowej) to ostrzeżenie i pominięcie.
5. **Rejestr rejestrów `Registries` i dwie fazy.** Każdy rejestr jest obiektem z `@Registered`, a `init` rejestru rejestrów woła `init` swoich elementów, więc inicjalizacja idzie rekurencyjnie także przez rejestry zagnieżdżone. Rejestr ma fazę:
   - `RegistryPhase.Bootstrap` (np. moduły): boot inicjalizuje go przed budową kontekstu z `RegistryContext` bez beanów (config i profile);
   - `RegistryPhase.Context` (domyślna): boot inicjalizuje go po zbudowaniu kontekstu, przed runnerami i startem serwerów, z beanami; kod budujący coś z rejestru robi to przy starcie kontekstu.
   Boot przechwytuje błąd `init`: `StartupError` z listą wszystkich problemów zatrzymuje start. Kontekst wystawia każdy rejestr jako bean.
6. **Moduły na rejestrze.** `CoilixModule` to obiekt z `@Registered`. Nazwa modułu (klucz `coilix.modules.<nazwa>.enabled`) to jego klucz w rejestrze `CoilixModules`: z nazwy klasy bez `Module` w kebab-case, jawne `name` tam, gdzie się różni (np. `opentelemetry`). `def name` znika z `CoilixModule`. `ServiceLoaderModuleLoader` zastępuje `RegistryModuleLoader`, a pliki `META-INF/services` modułów znikają.
7. **Katalogi komunikatów na rejestrze.** Katalog to obiekt z `@Registered` w rejestrze `MessageCatalogs`. `MessageFilesGenerator` i `MessageFilesCheck` czytają rejestr, a pliki `message-catalogs` znikają.
8. Testy wszystkich kroków, przewodnik o rejestrach w obu językach z przykładem w `99_docs`, użycie w demo, ADR, changelog `core` (**BREAKING**: plugin, `CoilixModule`, katalogi) i aktualizacja `CLAUDE.md`.

## Kryteria akceptacji

- Obiekt z `@Registered` trafia do każdego rejestru swojego typu bez żadnej ręcznej listy, także z jarów zależności.
- Rejestr działa statycznie bez kontekstu, a start aplikacji zatrzymuje się na pierwszym niepoprawnym rejestrze z listą wszystkich jego błędów.
- Klucz z nazwy klasy albo z jawnego `name` jest sprawdzany wzorcem rejestru; duplikat klucza to błąd.
- Bean `RegistryFilter[E]` (np. zależny od profilu) i `loadFilter(context)` wycinają elementy w aplikacji, a `declaredElements` dokłada elementy bez adnotacji.
- `@Registered` na klasie lub traicie nie kompiluje się.
- W repozytorium nie ma plików `META-INF/services/dev.coilix.context.CoilixModule` ani `META-INF/coilix/message-catalogs`, a wszystkie moduły i katalogi działają jak wcześniej.
- `sbt testFull doc`, `checkFormat`, `checkLicenses` i `demo/run` przechodzą.

## Poza zakresem

- Operacje CQRS, reaktory i GraphQL na rejestrach (osobne taski).

## Ryzyka i otwarte pytania

- Kompilacja przyrostowa może zostawić plik obiektu usuniętego lub przemianowanego; rejestr pomija go z ostrzeżeniem, a `clean` go usuwa.
- IntelliJ buduje własnym kompilatorem z jarem pluginu: nowa nazwa jara wymaga zmiany w `coilix-intellij` i w `.idea`.
