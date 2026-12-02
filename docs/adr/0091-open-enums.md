# 0091: Otwarte enumy i enumy zamiast tekstu o stałym zbiorze wartości

- Status: proponowana
- Data: 2026-12-02
- Task: COILIX-00043
- Rozwija: 0075 (JSON), 0078 (klient Admin API Keycloaka)

## Kontekst

Przegląd kodu pod kątem enumów pokazał pola typu `String`, które przyjmują wartości ze znanego zbioru: w modelach Keycloak Admin (wymagane akcje, typy zdarzeń i zdarzeń admina, protokoły, wymaganie kroku przepływu, ustawienia SSL, OTP i WebAuthn realmu, klucze realmu, typy poświadczeń i polityk), w ustawieniach `web` (`cors.allowed-methods`), `kafka` (`acks`, kompresja, mechanizm SASL, typy magazynów) i `keycloak` (`algorithms`). Tekst nie podpowiada wartości w IDE, nie wyłapuje literówek i każe szukać dozwolonych nazw w dokumentacji Keycloaka albo Kafki.

Zwykły enum nie wystarcza tam, gdzie zbiór należy do innego systemu. Keycloak dodaje typy zdarzeń i wymagane akcje w nowych wersjach, a rozszerzenia dodają własne. Dekoder, który odrzuca nieznaną nazwę, wywróciłby odczyt całego użytkownika albo realmu przez jedną wartość, o której klient nie wie.

## Decyzja

- **`@EnumOther`** w `02_annotations` oznacza jeden przypadek enuma `@Enumerated` z jednym parametrem `String`. Dostaje on każdą nazwę, której nie ma żaden inny przypadek, a przy zapisie oddaje ją bez zmian. `ReflectiveEnumResolver` znajduje taki przypadek i odrzuca przypadek bez parametru `String` oraz kilka przypadków `@EnumOther`. `EnumDefinition` ma pole `other`, więc config i JSON (planner makra pomija przypadek `@EnumOther` przy sprawdzaniu, czy enum ma tylko przypadki bez parametrów) obsługują otwarte enumy tym samym kodem. Przypadek tworzy się przez `apply` jego obiektu towarzyszącego, bo klasy przypadków enumów Scali mają flagę enum i refleksja nie wywołuje ich konstruktora.
- **`EnumResolver.nameOf` i `EnumResolver.valueOf`** zamieniają przypadek na nazwę i z powrotem, np. dla parametru zapytania albo listy nazw w jednym ustawieniu.
- **Keycloak Admin** dostaje otwarte enumy dla wszystkich pól o znanym zbiorze wartości. Wartości wzięto ze źródeł Keycloaka 26.8.0. Zostają tekstem pola bez zamkniętego zbioru: `type` zasobu autoryzacji, typ dostawcy komponentu (nazwa interfejsu Javy), `IdentityProvider.types`, podsumowanie synchronizacji i nazwa rodzaju reguły polityki w `PolicyRule`.
- **Ustawienia Coilix** dostają enumy zamknięte, bo zbiór jest znany, a literówka ma zatrzymać start: `HttpMethod` (teraz `@Enumerated` bez rozróżniania wielkości liter), `Acks`, `Compression`, `JwsAlgorithm`. Wyjątek: `SaslMechanism` i `StoreType` w Kafce są otwarte, bo pluginy dodają mechanizmy i typy magazynów.
- Ustawienia `processing` (`assignment`, `on-completion`, decyzje i etapy reguł błędów) zostają na razie tekstem: nieznana nazwa jest tam typowanym błędem `ProcessingSetupError`, a przejście na enumy configu zmienia ten przepływ, więc to osobna zmiana.

## Konsekwencje

- Zmiana niezgodna w API `keycloak-admin`, `kafka`, `keycloak` i `web`: pola i parametry przyjmują enumy zamiast tekstu.
- Literówka w otwartym enumie trafia do `Other` zamiast zatrzymać aplikację, więc otwarte enumy są tylko tam, gdzie zbiór należy do innego systemu.
- Nowa wartość Keycloaka działa od razu jako `Other`; dopisanie jej jako przypadku zmienia `Other("X")` na nowy przypadek, co aplikacja porównująca z `Other("X")` musi uwzględnić.
