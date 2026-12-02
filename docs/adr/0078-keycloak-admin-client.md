# 0078: Klient Admin API Keycloaka (`keycloak-admin`)

- Status: proponowana
- Data: 2026-12-02
- Task: COILIX-00042 (krok 2 i część kroku 3)
- Rozwija: 0077 (moduł keycloak i plan przeniesienia Admin API), 0075 (uchwyty JSON)

## Kontekst

ADR 0077 postanowił przenieść do Coilix pełne Admin API biblioteki `pawelwojcik7/keycloak` (`org.optimus:keycloak` 1.9.1) i ją wycofać. Biblioteka stoi na pekko-http i metodach generycznych w `F[_]`, trzyma realm w konfiguracji klienta (jeden klient zarządza jednym realmem), ma błędy z surowym ciałem odpowiedzi po redakcji, loguje rzeczywiste ścieżki (z nazwami użytkowników) i modele, które rozjechały się z API: `User.id` jako `UUID` (użytkownicy federacji mają inne identyfikatory), `requiredActions` jako zamknięty enum, `access` jako obiekt, brak `userProfileMetadata`. Opiekun poprosił o klienta ładniejszego, z lepszymi błędami i routingiem, z modelami sprawdzonymi z dokumentacją najnowszego Keycloaka.

## Decyzja

- **Moduł integracyjny `34_keycloak_admin`** (`coilix-keycloak-admin`, grupa wydań `keycloak`) zależy od `keycloak` i `json` oraz circe-jawn; na `IO`, `Resource` i kliencie Ember, bez pekko i `F[_]`.
- **Modele ze specyfikacji OpenAPI Keycloaka 26.8.2** (`docs-api/latest/rest-api/openapi.json`), z typowanymi identyfikatorami jako `@ValueType` (`UserId`, `RoleId`, `GroupId`, `ClientUuid`; identyfikatory to tekst). Odczyt i zapis są osobnymi typami: `User`/`NewUser`/`UserChange`, `Role`/`NewRole`/`RoleChange`; zmiana ma same pola `Option` i wysyła tylko ustawione, bo Keycloak zachowuje pola pominięte. Pola przestarzałe (`applicationRoles`, `socialLinks`, stare pola `CredentialRepresentation`) i eksperymentalne poświadczenia weryfikowalne zostały pominięte. Hasło (`PasswordCredential`) to `Secret` z własnym enkoderem, bo uchwyty `json` nie zapisują `Secret`.
- **`json` czyta wartości domyślne brakujących pól.** Keycloak pomija w odpowiedziach puste listy i mapy, więc makro `JsonMacro` wstawia wartość domyślną parametru case class, gdy pola brak (`null` nadal trafia do dekodera).
- **Routing:** `AdminPath` z segmentów stałych i nazwanych wartości. Każdy segment jest kodowany w całości, a wartość pusta, `.` albo `..` zatrzymuje żądanie (`Rejected`). Szablon ścieżki (`/admin/realms/{realm}/users/{user-id}`) tworzy `AdminOperation`, którym posługują się błędy i logi, więc nie powtarzają danych żądania. Realm wybiera się w każdym wywołaniu (`client.realm("shop")`), a nie w konfiguracji.
- **Serwisy** jako case classy budujące `AdminRequest` (metoda, ścieżka, zapytanie, ciało, odczyt odpowiedzi), wysyłane przez trait `KeycloakAdminClient`; aplikacja wysyła własne `AdminRequest` do endpointów jeszcze nieobjętych. `RolesApi` obsługuje role realmu i klienta (ta sama ścieżka względna), a `RoleMappingsApi` mapowania ról użytkownika (i w kolejnym kroku grup), zamiast powielania jak w bibliotece.
- **Błędy** `KeycloakError` jako enum: `Unreachable`, `Rejected`, `SignInRefused`, `Unauthorized`, `Forbidden`, `NotFound`, `Conflict`, `Invalid`, `ServerFailure`, `UnexpectedStatus`, `Unreadable`, `CreatedWithoutId`, każdy z `code` i `arguments` do tłumaczenia (zgodnie z COILIX-00034), `message` po angielsku do logów, `retryable` i `exception` (`KeycloakException`) dla wołającego, który postanowi przerwać. Ciało błędu czytane jest do `KeycloakProblem` (`errorMessage`, OAuth `error`/`error_description`, `field`/`params`/`errors`), a samo ciało nie jest zachowywane.
- **Tokeny** (`RefreshingAdminTokens`): token w `Ref`, wymiana `token-refresh-margin` przed wygaśnięciem, odświeżenie refresh tokenem, a po jego odrzuceniu nowe logowanie; `Mutex` sprawia, że odnawia jedno wywołanie. `401` porzuca token, którym wysłano żądanie (inny już wymieniony zostaje), i wysyła żądanie jeszcze raz. Czas z `IO.monotonic`, więc testy idą pod `TestControl`. Grant (`client_credentials` albo `password`) wynika z ustawień; błędna kombinacja przerywa start.
- **Konfiguracja** `coilix.keycloak.admin.clients.<nazwa>`; każdy klient ma własnego klienta Ember z `request-timeout`, zamykanego z kontekstem.
- **Testy** jednostkowe na atrapie Keycloaka w pamięci (http4s `Client.fromHttpApp`) i integracyjne na Keycloaku 26.8.2 w kontenerze.

## Konsekwencje

- Ten krok obejmuje użytkowników (konta, wyszukiwanie ze stronami i strumieniem, hasła, e-maile z akcjami, sesje, poświadczenia, tożsamości, grupy, mapowania ról), role realmu i klientów, role po id. Grupy, realmy, klienci, zakresy, dostawcy tożsamości i reszta przyjdą w kolejnych krokach na tych samych typach.
- Demo zakłada konto mechanika (`StaffAccounts`) przez klienta `northside`.
- `coilix-keycloak-admin` dokłada do aplikacji circe-jawn, który `web-circe` już miał.
