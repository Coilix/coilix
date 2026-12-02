# COILIX-00042: Keycloak: walidacja tokenów i pełne Admin API (`keycloak`, `keycloak-admin`)

> Projekt uzgodniony z opiekunem 2026-12-01 (ADR 0072); 2026-12-02 opiekun zdecydował przenieść do Coilix pełne API biblioteki `pawelwojcik7/keycloak` i wycofać ją po migracji bulldozera (ADR 0077). Wzorem walidacji są `KeycloakTokenAuthService`, `KeycloakJwtService`, `KeycloakJwksService` i `KeycloakAuthInfoMapper` z bulldozera, a klienta Admin API biblioteka `org.optimus:keycloak` 1.9.1. Koncepcje, nie kod (obie są na `F[_]`, a biblioteka na pekko-http).

## Cel

1. Aplikacja przyjmuje tokeny Keycloaka z wielu realmów, waliduje je lokalnie kluczami JWKS i zamienia na `Principal` z COILIX-00040, bez wołania Keycloaka przy każdym żądaniu.
2. Framework ma pełny klient Admin REST API Keycloaka na `IO`, więc bulldozer i inne aplikacje nie potrzebują osobnej biblioteki.

## Stan obecny

- Krok 1 zrobiony (ADR 0077): moduł `33_keycloak`.
- Krok 2 i część kroku 3 zrobione (ADR 0078): moduł `34_keycloak_admin`, użytkownicy, role realmu i klientów, role po id. Modele sprawdzane ze specyfikacją OpenAPI Keycloaka (`https://www.keycloak.org/docs-api/latest/rest-api/openapi.json`).
- `pawelwojcik7/keycloak` (1.9.1): moduły `domain` (modele, enumy, ADT błędów `KeycloakError`) i `core` (klient HTTP na pekko-http, `TokenManagerAtomic` z cache tokena i odświeżaniem, `RequestBuilder`/`ResponseExtractor`, redakcja, serwisy: `AttackDetection`, `AuthenticationManagement`, `Clients` z certyfikatami, zakresami i mapowaniami, `ClientScopes`, `Components`, `Groups`, `IdentityProviders`, `Keys`, `RealmKeys`, `ProtocolMappers`, `RealmsAdmin` ze zdarzeniami, role realmu i klientów, `RolesById`, `Root`, `Users` z kontami, hasłami, tożsamościami, sesjami, e-mailami, grupami i rolami, `UserProfile`, `UserStorageProviders`), testy integracyjne z Testcontainers.

## Kroki

1. **Walidacja tokenów** (zrobiony, ADR 0077): moduł funkcji `keycloak` na nimbus-jose-jwt i kliencie Ember, realmy z `coilix.keycloak.realms` po dokładnym `iss`, klucze w cache `keycloak-keys` z ponownym odczytem przy rotacji, zwalidowane tokeny w `keycloak-tokens`, `KeycloakClaimsMapper`, `KeycloakAuthenticator` zamiast `NoAuthenticator`, `KeycloakTestRealm`, 503 dla `Unavailable` w `web`, demo i testy z Keycloakiem w kontenerze.
2. **Rdzeń klienta Admin API** (zrobiony, ADR 0078): moduł integracyjny `keycloak-admin` (zależy od `keycloak` i `json`), nazwani klienci `coilix.keycloak.admin.clients.<nazwa>` (adres, realm, `client_credentials` albo hasło, sekret jako `Secret`), tokeny serwisowe w `Ref` z odświeżaniem przed wygaśnięciem i ponowieniem po 401, `KeycloakError` jako `EitherT[IO, KeycloakError, A]` (odpowiedź spoza 2xx, błędne żądanie, nieczytelna odpowiedź, transport), redakcja sekretów w błędach i logach, `KeycloakAdminTestkit` na kontenerze.
3. **Serwisy podstawowe** (zrobiony, ADR 0078, 0079): użytkownicy, grupy z mapowaniami ról i przenoszeniem, realmy (lista, tworzenie, ustawienia, zdarzenia, konfiguracja zdarzeń, grupy domyślne, klucze, wylogowanie), role realmu i klientów, `RolesById`, uprawnienia zarządzania; zgody i profil użytkownika przechodzą do kroku 5.
4. **Klienci i zakresy** (zrobiony, ADR 0080): klienci (CRUD, sekrety z rotacją, certyfikaty, zakresy, konto serwisowe, sesje, mapowania zakresów, ocena mapperów, przykładowy token, uprawnienia, tokeny rejestracji), zakresy klientów z domyślnymi zakresami realmu, mappery protokołów.
5. **Pozostałe obszary** (całe Admin API według OpenAPI Keycloaka, także to, czego biblioteka nie miała): dostawcy tożsamości, przepływy uwierzytelniania i wymagane akcje zrobione (ADR 0081), komponenty i dostawcy użytkowników (LDAP), profil użytkownika, wykrywanie ataków i informacje o serwerze zrobione (ADR 0082), usługi autoryzacji klientów (ADR 0083) i organizacje (ADR 0084) i drobne operacje istniejących obszarów (lokalizacja, polityki i typy klientów, częściowy import i eksport, zgody, impersonacja, sesje, magazyny kluczy, węzły klientów, ADR 0085) zrobione, workflows (funkcja podglądu, ADR 0086) zrobione; została introspekcja lekkich tokenów w `keycloak`. `client-templates` to dawna nazwa zakresów klientów obsługiwanych przez `ClientScopesApi`.
6. **Migracja i wycofanie**: przewodnik migracji z `org.optimus:keycloak`, przejście bulldozera, archiwizacja repozytorium biblioteki.

## Kryteria akceptacji

Krok 1:

1. Token z dozwolonego realmu z poprawnym podpisem daje `Principal` z rolami realmu i klientów; zły podpis, wygasły token i nieznany `kid` dają 401.
2. Token z realmu spoza listy daje 401 bez żadnego żądania do Keycloaka.
3. JWKS realmu jest pobierany raz przy równoległych żądaniach i odświeżany po rotacji kluczy (nieznany `kid`).
4. Testy integracyjne z Keycloakiem w kontenerze.

Kroki 2–5: każdy serwis biblioteki ma odpowiednik na `IO` z testem integracyjnym na Keycloaku w kontenerze; modele mają uchwyty `json`.

## Poza zakresem

- Obrazy i motywy stron logowania (`keycloak-image` bulldozera).
- Przypisania do organizacji i zakres danych (zostają w aplikacji, ADR 0072).
- Introspekcja lekkich tokenów (do rozważenia po kroku 2, gdy będzie klient z uwierzytelnieniem).
