# COILIX-00042: Keycloak: walidacja tokenów i klient (`keycloak`)

> Projekt uzgodniony z opiekunem 2026-12-01 (ADR 0072). Wzorem walidacji są `KeycloakTokenAuthService`, `KeycloakJwtService`, `KeycloakJwksService` i `KeycloakAuthInfoMapper` z bulldozera; klienta Admin API — biblioteka `pawelwojcik7/keycloak`. Koncepcje, nie kod (obie są na `F[_]`, a biblioteka na pekko-http).

## Cel

Aplikacja przyjmuje tokeny Keycloaka z wielu realmów, waliduje je lokalnie kluczami JWKS i zamienia na `Principal` z COILIX-00040, bez wołania Keycloaka przy każdym żądaniu.

## Stan obecny

- Bulldozer: Bearer z nagłówka, odczyt `iss` bez weryfikacji (realm), cache zwalidowanych tokenów, podpis RSA kluczem z JWKS realmu po `kid` (JWKS w cache per realm z deduplikacją), `iss`, `exp`/`nbf` z tolerancją 30 s, mapowanie claimów (role realmu i klientów, scopes, dane użytkownika, `locale`, sesja, własny `privacyLevel`).
- `pawelwojcik7/keycloak`: klient Admin REST API (realmy, klienci, użytkownicy, role, grupy, sesje) z cache tokena serwisowego i redakcją sekretów; bez walidacji tokenów.

## Zakres

1. **Moduł funkcji `keycloak`**: walidacja JWT (nimbus-jose-jwt) na `IO`, JWKS i zwalidowane tokeny w `10_cache` (COILIX-00041).
2. **Wiele realmów z listy dozwolonych** (`coilix.keycloak.realms` z issuerami). Token z innego realmu to 401 bez pobierania kluczy; odczyt `iss` przed weryfikacją służy tylko do wyboru realmu z listy.
3. **Mapowanie na `Principal`**: role realmu, role klientów, scopes, `locale` i claimy; własny typ przez `PrincipalMapper[A]`.
4. **Uwierzytelnianie**: `keycloak` implementuje SPI `Authenticator` z COILIX-00040, a filtr `web` (COILIX-00023) woła go przez rdzeń i wkłada `Principal` do kontekstu żądania, bez modułu integracyjnego.
5. **Później**: klient Admin API na kliencie Ember (wzór biblioteki: modele, serwisy, `EitherT` z typem błędu, cache tokena serwisowego, redakcja).

## Kryteria akceptacji

1. Token z dozwolonego realmu z poprawnym podpisem daje `Principal` z rolami realmu i klientów; zły podpis, wygasły token i nieznany `kid` dają 401.
2. Token z realmu spoza listy daje 401 bez żadnego żądania do Keycloaka.
3. JWKS realmu jest pobierany raz przy równoległych żądaniach i odświeżany po rotacji kluczy (nieznany `kid`).
4. Testy integracyjne z Keycloakiem w kontenerze.
