# 0088: Komunikaty z kluczem i moduł tłumaczeń w rdzeniu

- Status: proponowana
- Data: 2026-12-03
- Task: COILIX-00034 (krok 1)

## Kontekst

Komunikaty, które trafiają do ludzi (odpowiedzi API, błędy walidacji, powiadomienia aplikacji), były gotowym tekstem po angielsku. `Violation` ma już kod i argumenty, ale nie było czym go przetłumaczyć ani wspólnego typu komunikatu dla innych błędów. Opiekun chce tłumaczeń w rdzeniu, żeby moduły funkcji i aplikacje używały jednego mechanizmu.

## Decyzja

- **`Message` w `common`** (`dev.coilix.common.i18n`): klucz, pełny tekst domyślny po angielsku i nazwane argumenty. Każdy moduł może tworzyć komunikaty bez zależności od tłumaczeń, a logi i wyjątki używają tekstu domyślnego. `Violation.text` daje komunikat z kodem naruszenia jako kluczem i argumentami `{0}`, `{1}`.
- **Moduł rdzenia `12_i18n`** (`coilix-i18n`, `I18nModule`): `Translator` (`translate(message, locale)`, `localeOf(acceptLanguage)`, `defaultLocale`, `locales`) i domyślny `BundleTranslator` (`@ConditionalOnMissingBean`) tworzony w `IO` przy starcie. Bez globalnego stanu: translator jest beanem, a `message.in(locale)` z `given Translator` to forma zwięzła.
- **Pliki `.properties` w UTF-8** z nazwą bazową i językiem (`messages_pl.properties`, `messages_pt_BR.properties`, `messages.properties` bez języka). Format znany z JVM, bez parsera PO. Czytane są wszystkie pliki o danej nazwie z classpath, więc biblioteka dokłada swoje; pliki Coilix (`coilix/messages`) są czytane pierwsze, a nazwy z `coilix.i18n.bundles` po nich, więc aplikacja zmienia tekst Coilix samą linią w pliku.
- **Placeholdery `{nazwa}`** zamiast `MessageFormat`: bez ucieczek apostrofów i formatowania liczb, brakujący argument zostaje w tekście zamiast błędu.
- **Liczba mnoga** przez klucz z formą CLDR w nawiasie (`klucz[one]`, `klucz[few]`, `klucz[many]`, `klucz[other]`) wybieraną argumentem `count`. `PluralRule` zna reguły liczb całkowitych języków z formą pojedynczą i ogólną, polskiego, czeskiego i słowackiego, wschodnio- i południowosłowiańskich, francuskiego i portugalskiego oraz języków bez liczby mnogiej.
- **Kolejność szukania**: język, język bez kraju, język domyślny, plik bez języka, tekst domyślny komunikatu. Konfiguracja `coilix.i18n`: `default-locale` (domyślnie `en`), `locales`, `bundles` (domyślnie `[messages]`).
- Coilix ma polskie teksty standardowych naruszeń w `coilix/messages_pl.properties`.

## Konsekwencje

- Moduł nie ma nowych zależności zewnętrznych.
- Następne kroki COILIX-00034: klucze i argumenty w typach błędów rdzenia (ADR 0050–0053), błędy typowane w odpowiedziach `web` z kluczem i tekstem w języku z `Accept-Language`, narzędzie wypisujące klucze komunikatów.
- Klucze naruszeń pochodzą z nazw `val`, więc mogą się powtarzać między bibliotekami; komunikaty frameworka dostaną przedrostek przy kolejnym kroku.
