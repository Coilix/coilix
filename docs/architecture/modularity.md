# Niezależność modułów

## Cel

Użytkownik dodaje tylko te moduły, których potrzebuje. Aplikacja konsolowa używa `boot` i nie ma na classpath serwera HTTP, sterowników baz danych ani security. Dodanie `web` do zależności włącza endpointy bez zmiany kodu startowego.

## Warstwy

| Warstwa | Moduły | Wymagane | Może zależeć od |
|---|---|---|---|
| rdzeń | `common`, `annotations`, `config`, `context`, `concurrency`, `cluster`, `events`, `diagnostics`, `cache`, `security`, `i18n`, `metrics`, `entity` | tak | tylko rdzenia |
| start | `boot` | nie (kontekst można zbudować ręcznie) | rdzenia |
| testy | `testkit` | nie (tylko w zależnościach testowych) | rdzenia i `boot` |
| testy modułu | `elasticsearch-testkit` | nie (tylko w zależnościach testowych) | swojego modułu i `testkit` |
| funkcje | np. `web`, `json` | nie | rdzenia, nigdy od `boot` ani od innej funkcji |
| integracje | np. `web-circe`, `processing-kafka`, `keycloak-admin`, `elasticsearch` (`json` i model `entity`) | nie | rdzenia i dokładnie tych funkcji, które łączy |
| narzędzia | `compiler-plugin` | nie (tylko przy `@Slf4s` i `@Registered`) | niczego z frameworka w runtime |
| przykłady | `demo` | nie, niepublikowane | czegokolwiek |

## Zasady

1. **Rdzeń i `boot` nie znają modułów funkcji.** Nie zależą od nich w `build.sbt` i nie odwołują się do ich klas, nawet przez nazwę w stringu.
2. **Moduły funkcji nie zależą od siebie nawzajem.** Połączenie dwóch funkcji (np. JSON dla endpointów HTTP) idzie do osobnego modułu integracyjnego, który zależy od obu. Model wspólny dla wielu funkcji, jak autoryzacja (`security`, ADR 0073), leży w rdzeniu, więc integracje nie są potrzebne.
3. **Moduł funkcji podłącza się przez rejestr.** Udostępnia obiekt z `@Registered` rozszerzający trait `CoilixModule` z `context`, więc trafia do rejestru `CoilixModules` (ADR 0095). `boot` wczytuje moduły z rejestru i dodaje ich definicje beanów do kontekstu.
4. **Moduł można wyłączyć w configu** (`coilix.modules.<nazwa>.enabled = false`) mimo obecności na classpath.
5. **Ciężkie zależności zewnętrzne tylko w modułach funkcji.** Rdzeń zależy wyłącznie od biblioteki Scali, `slf4j-api`, bibliotek configu, skanera classpath, cats-effect i fs2 (ADR 0042, 0043), Caffeine (`cache`) i API OpenTelemetry bez SDK (`metrics`). Serwer HTTP, JDBC i kryptografia nie mogą trafić do rdzenia.
6. **Adnotacje.** Adnotacje rdzenia są w `annotations`. Adnotacje konkretnej funkcji (np. mapowania HTTP) trafiają do osobnego modułu Java tej funkcji (np. `processing-annotations`), a adnotacje czytane tylko przez makra mogą być w Scali w module funkcji (np. `@Get` w `web`), żeby `annotations` nie rosło o rzeczy niepotrzebne aplikacji bez tej funkcji.
7. **Każdy moduł funkcji ma test, że działa bez innych funkcji na classpath**, a `boot` ma test, że startuje bez żadnego modułu funkcji.

## Stan obecny

```
common ← config ← context ← boot ← testkit ← demo (testy)
                              boot ← demo
annotations ↗        ↖ web
                     ↖ entity ← elasticsearch → json
security (rdzeń) ← web, GraphQL
compiler-plugin (plugin kompilatora: @Slf4s i @Registered, w każdym module Scali)
```

- `boot` zależy tylko od `context`, `concurrency`, `events` i `diagnostics` (moduły rdzenia, które podłączają się przez `CoilixModule` jak moduły funkcji, ADR 0020, 0025 i 0040), więc pozostałe moduły rdzenia (`cluster`, `cache`, `security`, `i18n`, `metrics`, `entity`) dodaje aplikacja albo moduł, który ich używa. `web` zależy tylko od rdzenia (od `concurrency`, `diagnostics`, `security`, `i18n` i `metrics`). Pilnuje tego `checkModuleLayers` w buildzie.
- Numery katalogów idą zakresami (ADR 0018): biblioteki rdzenia `01`–`14`, `15_boot`, `16_testkit`, funkcje i integracje od `20`, niepublikowane aplikacje `90`–`98` i `99_docs`. Nowy moduł nie wymaga przenumerowania istniejących. Model autoryzacji ma numer rdzenia `11_security` (ADR 0073).
- Model danych jest w rdzeniu (`14_entity`), a baza w module integracyjnym `40_elasticsearch` (ADR 0102). Encja, zapytanie i repozytorium nie znają więc Elasticsearch; wskazuje go tylko `document` typu encji.
- `config` zawiera trzy formaty (HOCON, properties, YAML). YAML ciągnie `snakeyaml-engine` do rdzenia. Opcjonalnie: wydzielić `config-yaml` jako moduł funkcji. Niski priorytet, bo biblioteka jest mała.

## SPI

```scala
trait CoilixModule {
  def components: List[Class[?]]

  def collects: List[Class[? <: Annotation]] = Nil

  def definitionProcessors: List[DefinitionProcessor] = Nil

  def effectInterpreter: Option[EffectInterpreter] = None
}

trait ModuleLoader {
  def load(): List[RegistryEntry[CoilixModule]]
}
```

- Moduł podaje klasy komponentów, a nie gotowe definicje. `DefaultCoilixBootstrap` tworzy z nich definicje tym samym `BeanDefinitionFactory` co dla klas ze skanowania, więc działają adnotacje komponentów, `@Bean` w klasach `@Configuration` i metody cyklu życia.
- `RegistryModuleLoader` (w `context`) bierze moduły z rejestru `CoilixModules` (posortowane po kluczu) i pomija te z `coilix.modules.<nazwa>.enabled = false`, gdzie nazwa to klucz modułu w rejestrze: prosta nazwa klasy bez `Module` w kebab case albo nazwa z `@Registered(name = ...)`. Każdy wczytany i pominięty moduł trafia do logu.
- `ModuleLoader` ma `given ConfigPath` (`coilix.context.module-loader`) i `default`, więc można go podmienić, np. w testach.
- Moduł może zbierać klasy z własną adnotacją zamiast robić z nich beany (`collects`, ADR 0017). Dostaje je przez bean `CollectedComponents` i sam decyduje, kiedy je tworzy. Adnotację trzyma moduł adnotacji tej funkcji (np. `processing-annotations`), więc rdzeń jej nie zna.
- Definicje z modułów idą razem z definicjami ze skanowania, bez usuwania duplikatów. Konflikt (ten sam typ z modułu i z aplikacji) rozstrzygają istniejące reguły `@Primary` i `CandidateSelector`, a nie kolejność.

## Weryfikacja w buildzie

Zadanie `checkModuleLayers` (`project/ModuleLayers.scala`) sprawdza drzewo `dependsOn`: rdzeń i `boot` nie mogą przechodnio zależeć od modułów funkcji, a moduły funkcji od siebie nawzajem. Moduły funkcji podaje się mu w `build.sbt`; teraz są to `web`, `processing`, `logging`, `json` i `keycloak`, a `kafka`, `opentelemetry` i moduły integracyjne nie są sprawdzane. Kompilacja roota zależy od tego zadania, więc przypadkowa zależność przerywa `sbt testFull` z listą naruszeń.
