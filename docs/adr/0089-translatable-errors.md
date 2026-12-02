# 0089: Katalogi komunikatów, generator plików tłumaczeń i błędy Coilix z kluczami

- Status: proponowana
- Data: 2026-12-03
- Task: COILIX-00034 (zakresy 2, 4 i 5)
- Rozwija: 0088 (komunikaty z kluczem i moduł tłumaczeń), 0050–0053 (błędy typowane)

## Kontekst

ADR 0088 dodał `Message` i translator, ale błędy typowane rdzenia i modułów funkcji dawały tylko gotowy angielski tekst w `message`. Tekst powstawał w `match` z wartości, więc nie było statycznej listy komunikatów z ich wzorcami. Bez niej nie da się wygenerować plików tłumaczeń ani sprawdzić, czy pliki nadążają za kodem. Opiekun chce, żeby framework definiował komunikaty w kodzie tak, by generator zbierał je wszystkie i pisał pliki do ręcznego uzupełnienia, a test porównujący kod z plikami blokował build, gdy generatora nie uruchomiono. Typowane szablony zachowują semantykę funkcji przekazywanych po kolei (`_.name`, `_.email`) i błąd kompilacji przy złej liczbie placeholderów.

## Decyzja

- **Katalog komunikatów** (`MessageCatalog(keyPrefix)` w `common`): obiekt, którego `val`-e to definicje komunikatów (`MessageDefinition`): `MessageText` bez wartości, `MessageTemplate[T]` z wartościami czytanymi z wejścia `T`, a także `Violation` i `ViolationTemplate[T]`. `definitions` czyta je refleksją. Klucz to przedrostek katalogu i nazwa `val` w słowach rozdzielonych kropkami (`coilix.config.missing`, `coilix.validation.list.too.long`); makro liczy go przy kompilacji, a przedrostek bierze z katalogu, w którym stoi `val`.
- **Nazwane placeholdery z selektorów.** Szablon ma `%s`, a funkcje idą po kolei jak dotąd. Makro nadaje placeholderowi nazwę pierwszego pola czytanego z wejścia (`_.name` daje `{name}`, `_.target.getName` daje `{target}`, `e => describe(e.definitions)` daje `{definitions}`). Funkcja bez pola (`_.toString`, `_._1`) daje pozycję (`{0}`). `template` zwraca tekst angielski z nazwanymi placeholderami, a `apply(input)` daje `Message` z argumentami po nazwie. Kompilator odrzuca szablon z inną liczbą `%s` niż funkcji, inny specyfikator formatu i dwie różne funkcje czytające to samo pole; ta sama funkcja może się powtórzyć i daje ten sam placeholder.
- **Lista katalogów modułu** w zasobie `META-INF/coilix/message-catalogs`: pełne nazwy obiektów, po jednej w linii. Każdy moduł ma swoją listę, więc generator i kontrola działają na jednym module bez skanowania classpath.
- **`MessageFilesGenerator`** (aplikacja w `common`, `runMain` na classpath modułu) pisze `<nazwa bazowa>_<język>.properties` w katalogu zasobów: nad każdym kluczem tekst angielski jako komentarz, puste linie dla nowych komunikatów, po linii na formę liczby mnogiej języka dla komunikatu z argumentem `count`. Zachowuje przetłumaczone teksty i pomija klucze, których nie ma w kodzie. Komenda `sbt generateMessages` uruchamia go dla wszystkich modułów Coilix i demo.
- **`MessageFilesCheck.problems(katalog, nazwa bazowa, języki)`** w teście porównuje pliki modułu katalogu z jego komunikatami: brakujący klucz, klucz spoza kodu, zmieniony tekst angielski (komentarz różny od wzorca) i katalog spoza listy oznaczają „uruchom generator”; pusty tekst i placeholder, który nie jest argumentem, to praca tłumacza. Każdy moduł Coilix z komunikatami ma taki test dla polskiego, demo dla polskiego i angielskiego.
- **Błędy Coilix** (`ConfigError`, `ContextError`, `ClusterError`, `EventListenerError`, `PublishError`, `AuthenticationError`, `StartupError`, `ProcessingSetupError`, `ProcessorError`, `KeycloakError`) implementują `Translatable` (`text: Message`, `common`) przez katalogi swoich modułów (`ConfigMessages`, `ContextMessages`, `ClusterMessages`, `EventMessages`, `SecurityMessages`, `StartupMessages`, `ProcessingMessages`, `KeycloakMessages`). `message` to tekst angielski komunikatu, więc logi się nie zmieniają; `StartupError.Configuration` i `Context` oddają komunikat błędu, który opakowują. `KeycloakError.code` i `arguments` pochodzą z komunikatu: kody mają postać `coilix.keycloak.not.found`, a argumenty nazwy pól (`operation`, `status`, `problem`, `reason`).
- **Naruszenia walidacji** mają nazwane argumenty (`Violation.arguments: List[(String, String)]`), a `StandardViolations` jest katalogiem z przedrostkiem `coilix.validation`.
- **Reguły liczby mnogiej i wypełnianie placeholderów** (`PluralRule` z listą form języka, `PluralCategory`, `Placeholders`) przeszły z `i18n` do `common`, bo generator i kontrola działają w modułach niższych niż `i18n`. `MessageCoverage` z poprzedniej wersji tego kroku zastąpiła kontrola plików.
- **Problemy HTTP po języku żądania.** `web` zależy od `i18n`: `HttpProblem.response(errorId, translator, languages)` tłumaczy `detail` (kod problemu jest kluczem) i komunikaty naruszeń na język, który `Translator` wybiera z `Accept-Language` i lokalizacji podmiotu (`RequestContext.languages`), i podaje go w `Content-Language`. Bez beana `Translator` zostaje angielski (`Translator.untranslated`). Problemy Coilix mają katalog `WebMessages` (`coilix.web.not.found`, `coilix.web.missing.parameter` itd.), a `HttpProblem.of(status, komunikat)` buduje problem z komunikatu katalogu aplikacji.
- Teksty w module, który definiuje komunikat: każdy moduł ma swój `coilix/messages_pl.properties`.

## Konsekwencje

- Nowy komunikat widoczny dla ludzi powstaje w katalogu modułu; test modułu pada, dopóki ktoś nie uruchomi `sbt generateMessages` i nie przetłumaczy pustych linii.
- Komunikat z liczbą wymaga argumentu `count`, czyli pola `count` na wejściu szablonu (np. `JobCount(count: Int)` w demo).
- Argumenty z opisem po angielsku (`MissingBean.description`, `InvalidSettings.problem`, powody z wyjątków) zostają po angielsku także w tłumaczeniu; rozbicie ich na osobne przypadki to praca na później.
- Generator pomija klucze spoza katalogów modułu, więc aplikacja nadpisuje teksty Coilix w osobnym pliku późniejszej nazwy bazowej z `bundles`.
- Pole `arguments` problemu i naruszeń zostaje w odpowiedzi bez tłumaczenia, żeby klient mógł zbudować własny tekst.
