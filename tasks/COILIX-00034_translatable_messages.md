# COILIX-00034: Komunikaty błędów z kluczem i moduł tłumaczeń w rdzeniu

> Uwaga opiekuna z 2026-11-27: `Violation` daje późniejsze łatwe tłumaczenie komunikatów, gdy dojdzie i18n, a dziś komunikaty błędów są definiowane w miejscu rzucenia. Komunikat, który trafi do API, nie da się wtedy przetłumaczyć. Moduł tłumaczeń prawdopodobnie powinien być częścią rdzenia Coilix.

## Cel

- Każdy komunikat błędu, który może trafić do użytkownika końcowego (odpowiedź API, błąd walidacji, błąd startu widoczny dla operatora), ma stały klucz i argumenty, a tekst powstaje dopiero przy prezentacji, w języku odbiorcy.
- Rdzeń Coilix daje moduł tłumaczeń: pakiety komunikatów na język, wybór języka (`Locale`), liczba mnoga i nazwane argumenty, a brak tłumaczenia wraca do tekstu domyślnego.

## Stan obecny

- Zakres 1 i 3 zrobione (ADR 0088): `Message` w `common` (klucz, tekst domyślny, nazwane argumenty), `Violation.text`, moduł rdzenia `12_i18n` z `Translator` i `BundleTranslator` na plikach `.properties` w UTF-8, liczba mnoga CLDR przez `klucz[forma]`, `localeOf` dla `Accept-Language`.
- Zakres 2, 4 i 5 zrobione (ADR 0089): katalogi komunikatów (`MessageCatalog`, `MessageText`, `MessageTemplate`, `Violation`, `ViolationTemplate`) z placeholderami nazwanymi od pól i kontrolą przy kompilacji, `MessageFilesGenerator` (`sbt generateMessages`) piszący pliki języków do uzupełnienia, `MessageFilesCheck` w testach, błędy rdzenia, `processing` i `KeycloakError` jako `Translatable` z katalogów modułów i polskimi tekstami, problemy `web` w języku z `Accept-Language` (`WebMessages`, `HttpProblem.of`). Task zrobiony.
- `Violation` i `ViolationTemplate` w `common/validation` (COILIX-00022) już mają kod wyprowadzany z nazwy `val` i argumenty, więc nadają się do tłumaczenia.
- Typy błędów z ADR 0050–0053 (`ContextError`, `StartupError`, `ConfigError`, `ProcessingSetupError`, `ProcessorError`, `EventListenerError`, `PublishError`) budują `message` z interpolacji w swoim `match`. Tekst jest po angielsku i nie ma klucza, więc nie da się go przetłumaczyć ani rozpoznać w kliencie inaczej niż po treści.
- Wyjątki frameworka (`ConfigurationException`, `InvalidProcessorException`…) dostają gotowy tekst w konstruktorze.

## Zakres

1. Model komunikatu: klucz (jak kod `Violation`), argumenty nazwane i tekst domyślny. Wspólny dla `Violation`, przypadków enumów błędów i wyjątków frameworka.
2. Przypadki enumów błędów z ADR 0050–0053 dostają klucz i argumenty zamiast gotowego tekstu; `message` zostaje jako tekst domyślny po angielsku, więc logi się nie zmieniają.
3. Moduł tłumaczeń w rdzeniu: ładowanie pakietów z classpath (format do wyboru: `.properties`, PO), `Locale` z konfiguracji i z żądania, liczba mnoga (reguły CLDR), nazwane argumenty, tryb bez tłumaczeń jako domyślny.
4. Integracja z warstwą HTTP (COILIX-00023): błąd typowany zamieniony na odpowiedź niesie klucz, argumenty i tekst w języku z `Accept-Language`.
5. Narzędzie, które wypisuje wszystkie klucze komunikatów frameworka i aplikacji, żeby tłumacz dostał kompletną listę.

## Proponowany projekt

Składniki: rozwiązywanie komunikatu po nazwie, argumentach i `Locale`, pakiet tłumaczeń, jego ładowanie, reguły liczby mnogiej, interpolacja argumentów, parser PO i tłumaczenie `Violation` po jego nazwie. Bez globalnego stanu: bean tłumaczeń w kontekście, API w `IO` tam, gdzie ładuje pliki, i nazwy w stylu Coilix.

## Kryteria akceptacji

1. Błąd walidacji i błąd typowany zwrócone przez HTTP mają klucz, argumenty i tekst w języku z `Accept-Language`, a bez tłumaczenia tekst domyślny.
2. Żaden przypadek enumów błędów z ADR 0050–0053 nie składa tekstu bez klucza.
3. Aplikacja dodaje tłumaczenie komunikatu frameworka plikiem na classpath, bez kodu.

## Poza zakresem

- Tłumaczenie logów: logi zostają po angielsku, dla operatorów.

## Ryzyka i otwarte pytania

- Zależność od COILIX-00023 (HTTP) dla kryterium 1; pierwsze kroki (model komunikatu, klucze w enumach błędów) nie czekają na HTTP.
