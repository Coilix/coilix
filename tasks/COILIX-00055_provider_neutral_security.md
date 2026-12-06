# COILIX-00055: Bezpieczeństwo niezależne od dostawcy tożsamości

## Cel

Model bezpieczeństwa i `web` nie zakładają Keycloaka: `Principal`, role i poświadczenia są ogólne, a Keycloak jest jednym z dostawców, który wypełnia je ze swojego tokenu. Decyzje opisuje ADR 0098.

## Stan obecny

- `Principal` ma role realmu, role klientów i scopes, `Role` ma źródło (`RoleSource`) z `coilix.security.client-id`, `Credentials` ma tylko `Bearer`, a `WebRouter` odrzuca każdy inny nagłówek `Authorization`.

## Zakres

1. `Principal(id, name, roles, locale, attributes)` i `Role` bez `source`; usunięcie `RoleSource`, `SecuritySettings` i `coilix.security.client-id`.
2. `Credentials` jako otwarty trait z `BearerToken`.
3. `CredentialsReader` w `web` z domyślnym `BearerCredentialsReader`, wymienialny beanem aplikacji.
4. Keycloak: `coilix.keycloak.client-id`, role realmu i klienta aplikacji w `roles`, scopes w atrybucie `scope`, odrzucenie poświadczeń innych niż `BearerToken`.
5. `PrincipalMapper[A].map(principal, context): EitherIO[UserRefusal, A]` i `@Context user: A` (także `Option[A]`), mapper raz na żądanie, odmowa jako `401`/`403`/`503`, kontrola mapperów przy starcie; użycie w demo (`WorkshopStaff`, odmowa pracownika na urlopie).
6. Testy, przewodniki EN/PL (security, keycloak, http-endpoints), changelogi.

## Kryteria akceptacji

- Endpoint przyjmuje użytkownika z własnych poświadczeń aplikacji (własny `CredentialsReader` i `Authenticator`), a inny schemat `Authorization` i pusty token dają `401`.
- Role z `Principal.roles` dają role i uprawnienia aplikacji; dwie role z tą samą nazwą przerywają start.
- Endpoint z `@Context` typu aplikacji dostaje wynik jej `PrincipalMapper`, a brak mappera przerywa start.
- Keycloak liczy role realmu i role klienta z `coilix.keycloak.client-id`, a bez niego tylko role realmu.
