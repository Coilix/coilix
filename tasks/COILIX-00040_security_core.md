# COILIX-00040: Model autoryzacji w rdzeniu (`security`)

> Zrobiony (ADR 0073). Projekt uzgodniony z opiekunem 2026-12-01 (ADR 0072). Wzorem jest `2_common/auth` bulldozera (`Role`, `PrivilegeProvider`, `SecuredResourceSettings`, `AuthorizationIndex`) i dokument `authorization-keycloak-business-partner-model.md`; koncepcje, nie kod.

## Cel

Coilix ma jeden model tożsamości i uprawnień, z którego korzystają `web`, GraphQL i inne moduły funkcji bez modułów integracyjnych. Role i uprawnienia są kodem (case objecty), więc adnotacje przyjmują obiekty, a literówka jest błędem kompilacji. Domyślnie wszystko wymaga uwierzytelnienia.

## Stan obecny

- `22_security` to pusty moduł funkcji. Nie ma `Principal`, ról ani adnotacji.
- Bulldozer ma role jako case objecty z kompozytami, zasoby (`SecuredResourceSettings` z kluczem i `PrivacyLevel`), uprawnienia per zasób (`Agreement --> Permissions(...)`) i `AuthorizationIndex` (rola → zasób → uprawnienia, nieznana rola z tokenu to błąd). Egzekwowanie jest wyłączone (`INIT-…-AUTHZBUILD`: `filter = true` w pięciu builderach GraphQL).
- Docelowy model bulldozera (`OPTIMUS-00006`): Keycloak tylko dla tożsamości i globalnych ról platformowych, autoryzacja domenowa w backendzie przez przypisania (`Assignment`: użytkownik, organizacja, role, SELF/DESCENDANTS) w kontekście aktywnej organizacji, zakres danych w Elasticsearch i widoczność INTERNAL/EXTERNAL.

## Zakres

1. **Moduł rdzenia `11_security`** bez zależności zewnętrznych (pusty `22_security` znika).
2. **`Principal`**: identyfikator, nazwa, role realmu, role klientów, scopes, `locale` i surowe claimy. `PrincipalMapper[A]` jako bean daje własny typ aplikacji (np. `FleetUser` z poziomem prywatności), dostępny w endpoincie przez `@Context`.
3. **Role i uprawnienia jako kod**:
   - `Role` (case object) z kompozytami i nazwą w źródle tożsamości; role realmu i role klienta aplikacji (`client-id` z configu) rozróżnione,
   - `SecuredResource` z kluczem, `Permission` jako akcja na zasobie (`Agreements.Read`), przypisanie ról do uprawnień,
   - indeks uprawnień spłaszczający role i kompozyty, wyliczany przy starcie.
4. **Adnotacje** (Scala, czytane makrem): `@Public`, `@RolesAllowed(PlatformRole.Admin)`, `@Requires(Agreements.Read)`, nad metodą albo traitem.
5. **SPI `PermissionResolver`**: `Principal` i kontekst żądania → efektywne uprawnienia. Domyślny bierze role z tokenu i indeks z kodu. Aplikacja wpina własny, np. bulldozer z przypisaniami i aktywną organizacją z nagłówka.
6. **SPI `Authenticator`**: poświadczenia z żądania (np. Bearer token) → `EitherT[IO, AuthenticationError, Principal]`. `web` woła go z rdzenia, a implementację dostarcza moduł funkcji, np. `keycloak` (COILIX-00042), więc nie potrzeba modułu integracyjnego.
7. **Polityka**: domyślna odmowa; decyzja autoryzacyjna jako typowany wynik (`Unauthenticated`, `Forbidden` z brakującą rolą albo uprawnieniem), który moduły funkcji tłumaczą na swój protokół (401/403 w `web`).

## Kryteria akceptacji

1. `@RolesAllowed` i `@Requires` przyjmują tylko obiekty `Role` i `Permission` (string albo zły typ to błąd kompilacji).
2. Rola kompozytowa daje uprawnienia swoich składowych, a indeks liczy efektywne uprawnienia zbioru ról.
3. Domyślny `PermissionResolver` z rolami z `Principal` przepuszcza i odrzuca zgodnie z adnotacjami; własny resolver z kontekstem żądania zastępuje go beanem.
4. Moduł nie zależy od bibliotek zewnętrznych ani od modułów funkcji (`checkModuleLayers`).

## Poza zakresem

- Egzekwowanie w HTTP (COILIX-00023 krok 1), walidacja JWT i Keycloak (COILIX-00042).
- Przypisania, kontekst organizacji, zakres danych i widoczność INTERNAL/EXTERNAL: w aplikacji, przez `PermissionResolver`.
