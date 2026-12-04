# 0095: Rejestry obiektów z `@Registered` i plugin `coilix-compiler-plugin`

- Status: proponowana
- Data: 2026-12-04
- Task: COILIX-00050
- Zmienia: 0089 (lista katalogów komunikatów) i podłączanie modułów przez `META-INF/services` (COILIX-00010)

## Kontekst

Moduły podłączały się przez ręczne pliki `META-INF/services/dev.coilix.context.CoilixModule`, a katalogi komunikatów przez ręczne pliki `META-INF/coilix/message-catalogs`. Każdy nowy mechanizm oparty na zbiorze obiektów (operacje i reaktory taśmy CQRS, GraphQL) potrzebowałby kolejnej takiej listy. Lista rozjeżdża się z kodem, a błąd widać dopiero w runtime. Część użyć (kodeki, makra, testy bez kontekstu) potrzebuje zbioru statycznie, bez kontekstu IoC.

## Decyzja

- **`@Registered(name = "")`** w `annotations`, tylko na obiekcie. Plugin kompilatora zapisuje dla każdego oznaczonego obiektu plik `META-INF/coilix/registered/<binarna nazwa obiektu>` z jawną nazwą. Adnotacja na klasie albo traicie to błąd kompilacji.
- **Plugin `coilix-compiler-plugin`** (`03_compiler_plugin`, pakiet `dev.coilix.compiler`) zastępuje `coilix-slf4s-plugin` bez okresu przejściowego: ma fazy `@Slf4s` i `@Registered` i działa w każdym module Scali Coilix.
- **`Registry[E]`** w `common`: elementy to zapisane obiekty, które są `E`, i `declaredElements`. `KeyBuilder` buduje klucz z prostej nazwy klasy i ma wzorzec, który obowiązuje też jawną nazwę. Duplikat klucza, klucz niezgodny ze wzorcem i obiekt, którego nie da się wczytać (ostrzeżenie i pominięcie, np. po kompilacji przyrostowej), są obsłużone przy ładowaniu. Wynik siedzi w jednej `AtomicReference`.
- **`init(context: RegistryContext): IO[Unit]`.** `RegistryContext` to SPI w `common` (`property`, `profiles`, `beans[T]`, `classLoader`), więc `common` nie zależy od `config` ani `context`; boot implementuje je jako `EnvironmentRegistryContext`. Filtrami są beany `RegistryFilter[E]` i `loadFilter(context)`, stosowane przed sprawdzeniem kluczy. Użyty przed `init` rejestr ładuje się z pustym kontekstem, bez filtrów.
- **`Registries` i dwie fazy.** Każdy rejestr jest obiektem z `@Registered`, więc trafia do rejestru rejestrów, a `RegistryGroup.initPhase` schodzi rekurencyjnie przez grupy zagnieżdżone i zbiera błędy wszystkich rejestrów. `DefaultCoilixBootstrap` inicjalizuje fazę `Bootstrap` przed planowaniem kontekstu (bez beanów; np. moduły) i fazę `Context` po zbudowaniu kontekstu, a przed jego startem, czyli przed runnerami i serwerami. Błąd zatrzymuje start jako `StartupError.InvalidRegistries` z listą wszystkich problemów. Każdy rejestr jest beanem nazwanym jak rejestr (`coilixModules`, `messageCatalogs`, `registries`). Bootstrap działa też w testkicie, więc testy mają te same rejestry.
- **Moduły na rejestrze.** `CoilixModule` to obiekt z `@Registered` w rejestrze `CoilixModules` (`KeyBuilder.kebabCase("Module")`, faza `Bootstrap`). Nazwa modułu, także w `coilix.modules.<nazwa>.enabled`, to klucz w rejestrze; `def name` znika, `ModuleLoader.load` zwraca `RegistryEntry[CoilixModule]`, a `RegistryModuleLoader` zastępuje `ServiceLoaderModuleLoader`. Moduł `opentelemetry` ma jawną nazwę, a moduł demo zmienia nazwę na `fleet-diagnostics`, bo jego dotychczasowa nazwa `diagnostics` pokrywała się z modułem rdzenia.
- **Katalogi komunikatów na rejestrze** `MessageCatalogs`. `MessageFilesGenerator` bierze katalogi z pakietu, a `MessageFilesCheck` z tego samego wpisu classpath co katalog i zgłasza katalog bez `@Registered`.

## Konsekwencje

- Nowy element zbioru to jedna adnotacja; nie ma list do pilnowania, a błędy kluczy zatrzymują start z pełną listą.
- Rejestr jest globalny dla JVM i pamięta ostatnią inicjalizację: kontekst testowy z beanem filtra zostawia rejestr przefiltrowany do startu kolejnego kontekstu.
- Kod skompilowany bez pluginu nie trafia do rejestru sam; dokłada się go przez `declaredElements`.
- Zmiana niezgodna: nazwa pluginu, `CoilixModule` i katalogi komunikatów (migracja w changelogu `core`). IntelliJ i repozytorium `coilix-intellij` muszą wskazywać nowy jar `coilix-compiler-plugin.jar`.
- Na rejestrach staną operacje i reaktory taśmy CQRS oraz GraphQL (COILIX-00025).
