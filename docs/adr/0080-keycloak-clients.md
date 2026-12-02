# 0080: Klienci i zakresy klientów w kliencie Admin API

- Status: proponowana
- Data: 2026-12-02
- Task: COILIX-00042 (krok 4)
- Rozwija: 0078 (klient Admin API Keycloaka), 0079 (grupy, realmy, `EitherIO`)

## Kontekst

Krok 4 COILIX-00042 przenosi z biblioteki `pawelwojcik7/keycloak` klientów, zakresy klientów i mappery protokołów. W bibliotece mapowania zakresów (`scope-mappings`) i mappery protokołów były osobnymi serwisami dla klienta i dla zakresu, choć Admin API ma dla nich te same operacje.

## Decyzja

- **`ClientsApi`**: lista z `ClientQuery` (`clientId`, `search`, `q` atrybutów, `viewableOnly`), `find` po `clientId`, tworzenie z id z `Location`, zmiana, usunięcie, sekret (odczyt, nowy, poprzedni z rotacji i jego unieważnienie), klucze i certyfikaty (`certificates/{attr}` z generowaniem), domyślne i opcjonalne zakresy, konto serwisowe, sesje i ich liczniki, `push-revocation`, ocena mapperów i przykładowy token dostępu (`Json`), uprawnienia zarządzania i tokeny rejestracji klientów (`clients-initial-access`).
- **`ClientScopesApi`**: lista, `find` po nazwie, tworzenie, zmiana, usunięcie oraz zakresy, które dostają nowi klienci (`default-default-client-scopes`, `default-optional-client-scopes`).
- **Wspólne serwisy**: `ProtocolMappersApi` dla klienta i zakresu; `RoleMappingsApi` przyjmuje ścieżkę mapowań i nazwę parametru klienta, więc obsługuje `role-mappings` użytkowników i grup oraz `scope-mappings` klientów i zakresów (`RoleMappingsApi.roles`, `RoleMappingsApi.scopes`).
- **Modele** `Client`, `NewClient`, `ClientChange` generowane ze specyfikacji OpenAPI Keycloaka 26.8.2, bez `authorizationSettings` (usługi autoryzacji przyjdą osobno) i pól przestarzałych. Sekret, klucz prywatny i tokeny rejestracji to `Secret`; modele zapisu nie mają sekretu, bo nowy sekret generuje `regenerateSecret`. `ProtocolMapper` służy do odczytu i zapisu: nowy nie ma id, zmieniany jest wysyłany z id.
- **Testy integracyjne** potwierdzają na Keycloaku, że nowy sekret loguje przez `client_credentials`, że `PUT` klienta scala atrybuty, a claimy mapperów zakresu i klienta trafiają do przykładowego tokenu.

## Konsekwencje

- Zostaje krok 5: dostawcy tożsamości, przepływy uwierzytelniania, komponenty i dostawcy użytkowników, profil użytkownika, wykrywanie ataków, informacje o serwerze, usługi autoryzacji klientów.
