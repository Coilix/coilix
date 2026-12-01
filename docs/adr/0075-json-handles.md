# 0075: Uchwyty JSON i most do HTTP

- Status: proponowana
- Data: 2026-12-01
- Task: COILIX-00024 (krok 1), COILIX-00023 (krok 2)
- Rozwija: 0072 (projekt modułów web, security, cache i JSON), 0074 (szkielet modułu web)

## Kontekst

ADR 0072 ustalił, że typ dostaje jeden uchwyt (`EncoderObject`, `DecoderObject`, `JsonObject`) na circe, jak w implicits, a `web` dostaje JSON przez moduł integracyjny `web-circe`. Ten ADR zapisuje decyzje z implementacji pierwszego kroku, bez opisu kształtu (`Shape`), który przyjdzie w kroku 2.

## Decyzja

- **Moduł funkcji `31_json`** (grupa wydań `json`, artefakt `coilix-json`) zależy od `config` i `circe-core` 0.14.17 (0.15 jest wciąż milestone). Uchwyty są traitami rozszerzającymi `Encoder`, `Decoder` i `Codec` circe, więc `given` z `derives` w towarzyszu typu wystarcza circe dla typu, jego `Option`, kolekcji i map bez importów. Moduł nie ma beanów, więc nie ma `CoilixModule`.
- **Własne makro zamiast wyprowadzania circe.** `JsonPlanner` czyta typ do planu z samych danych (`JsonPlan`: nazwy pól, `Type[?]`, bez symboli `quotes.reflect`), a `JsonMacro` generuje z niego kod, jak `HttpEndpointsMacro` (ADR 0074). Makro rozpoznaje pola po kształcie (`EditOption`, `Option`, `List`, `Vector`, `Set`, `Seq`, `Map[String, _]`), potem bierze istniejący `Encoder`/`Decoder`, a dopiero gdy go nie ma, `@ValueType` i enum bez parametrów. Dzięki temu typy rdzenia działają bez `given` importowanych przez użytkownika, a pole bez kodeka daje błąd kompilacji ze ścieżką pola i nazwą uchwytu do dodania.
- **Tylko typ wyprowadzany jest rozkładany jako case class albo typ zamknięty.** Typ pola musi mieć własny uchwyt (albo być typem wartości lub enumem), żeby kształt JSON typu był opisany w jednym miejscu. Wyjątkiem są przypadki sealed traitu, które nie mają własnych uchwytów.
- **Nazwy enumów z `EnumResolver` z `config`.** Enum z `@Enumerated` używa w runtime tej samej `EnumDefinition` co konfiguracja (`@EnumName`, aliasy, `ignoreCase`, kontrola powtórzeń). Enum bez adnotacji zapisuje się nazwami przypadków z kodu.
- **Typ wartości** czyta się przez jego konstruktor; wyjątek z konstruktora staje się błędem dekodowania z samym komunikatem (bez prefiksu `requirement failed:`). `emapTry` circe wkłada do komunikatu stos wywołań, który trafiłby do odpowiedzi `400`, więc nie jest używany.
- **Sealed trait i enum z parametrami** w formie `TypeEncoding.Wrapped` z ADR 0072: obiekt z jednym polem nazwanym jak przypadek, case object jako `{}`. Przypadek rozpoznaje `TypeTest` syntetyzowany przez kompilator, a case object porównanie z jego wartością. Dyskryminator przyjdzie w kroku 2.
- **`EditOption`** w formacie implicits: `NoEdit` jako `null`, `SetTo(None)` jako `{"value":null}`, `SetTo(Some(x))` jako `{"value":x}`; brak pola też czyta się jako `NoEdit`.
- **`Secret` tylko w dekoderze.** Plan dla zapisu odrzuca `Secret` w każdym miejscu typu błędem kompilacji z podpowiedzią. Nie ma `Encoder[Secret]`, więc także ręczne `asJson` się nie kompiluje.
- **Typy rekurencyjne** wskazują na wyprowadzany uchwyt (`JsonPlan.Recursive`), a nie na `given` szukany w jego własnej definicji. Uchwyt i jego kodeki powstają leniwie przy pierwszym użyciu.
- **Moduł integracyjny `32_web_circe`** (grupa wydań `web`, artefakt `coilix-web-circe`) daje `given` `BodyReader`/`BodyWriter` z `import dev.coilix.web.circe.given` tylko dla typów z uchwytem i ich list, żeby `String` dalej był tekstem. Ciała czyta `circe-jawn` z bajtów; błąd daje `400` `web.bad-body` z powodem i ścieżką pola, np. `Missing required field at .slot`.
- `WebTestClient` dostaje `patch`.

## Konsekwencje

- Aplikacja z JSON w endpointach dodaje `coilix-web-circe`, który przynosi `coilix-web` i `coilix-json`.
- Zmiana kształtu (`removeField`, `renameField`, `addField`) wymaga dziś osobnego typu odpowiedzi; przyjdzie z `Shape` w kroku 2 COILIX-00024.
- `ParamDecoder` dla `@ValueType` i `@Enumerated` w ścieżce i zapytaniu (ADR 0074) nie jest częścią tego kroku.
