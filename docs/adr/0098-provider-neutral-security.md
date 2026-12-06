# 0098: Bezpieczeństwo niezależne od dostawcy tożsamości

- Status: proponowana
- Data: 2026-12-06
- Task: COILIX-00055
- Zastępuje częściowo: 0073 (model autoryzacji w rdzeniu)
- Rozwija: 0074 (szkielet `web`), 0077 (tokeny Keycloaka)

## Kontekst

Model z ADR 0073 miał kształt tokenu Keycloaka: `Principal` z rolami realmu, rolami klientów i scopes, `Role.source` (`RoleSource.Realm` albo `Client`) z `coilix.security.client-id`, a `Credentials` z jednym przypadkiem `Bearer`. `web` przyjmował tylko nagłówek `Authorization: Bearer`, a każdy inny odrzucał. Własny `Authenticator` dało się podać, ale inny dostawca (własna baza użytkowników, klucze serwisów, LDAP, inny dostawca OpenID Connect) musiał udawać role realmu i klienta i mógł dostać tylko token Bearer.

## Decyzja

- **`Principal` bez pojęć dostawcy**: `id`, `name`, `roles: Set[String]`, `locale` i `attributes`. Dostawca wpisuje do `roles` wszystkie role, które nadaje, a resztę wiedzy do `attributes`.
- **Rola to tylko nazwa**: `Role` ma `name`, `permissions` i `composites`, bez `source`. `RoleSource`, `SecuritySettings` i `coilix.security.client-id` znikają. `PermissionIndex` szuka ról po nazwie, a dwie role z tą samą nazwą przerywają start.
- **Otwarte `Credentials`**: trait, a framework daje `BearerToken`. Aplikacja deklaruje własny rodzaj (np. klucz serwisu) i `Authenticator`, który go przyjmuje. `toString` poświadczeń nie zdradza sekretu.
- **`CredentialsReader` w `web`**: bean czyta poświadczenia z żądania (`Either[AuthenticationError, Option[Credentials]]`). Domyślny `BearerCredentialsReader` czyta `Authorization: Bearer`, a własny bean aplikacji go zastępuje i może do niego sięgnąć. Brak poświadczeń to żądanie anonimowe, a odrzucone poświadczenia dają `401`.
- **Użytkownik aplikacji**: `PrincipalMapper[A].map(principal, context: AccessContext): EitherIO[UserRefusal, A]`. Mapper jest beanem, więc wzbogaca użytkownika z dowolnego źródła i z wartości żądania (nagłówki w `AccessContext`), a odmawia typowanym `UserRefusal` (`Unauthenticated`, `Forbidden`, `Unavailable`) z komunikatem katalogu aplikacji; `web` odpowiada na nie `401`, `403` i `503`. Kontrakt leży w `11_security` i nie zna HTTP, więc posłuży też innym wejściom. Parametr `@Context` typu `A` innego niż `Principal`, `Option[Principal]`, `AccessContext` i `RequestContext` (także `Option[A]`) dostaje wynik mappera, a parametry endpointu czyta się w `EitherIO[HttpProblem, *]`. Makro woła mapper danego typu raz na żądanie, także gdy kilka parametrów ma ten typ. Wymagane mappery trafiają do `Endpoint.beans`, a start przerywa się, gdy kontekst nie ma któregoś z nich. Bez użytkownika wymagany typ daje `401`, a `Option[A]` daje `None`.
- **Keycloak jako jeden z dostawców**: `KeycloakClaimsMapper` składa `roles` z ról realmu i ról klienta aplikacji z `coilix.keycloak.client-id`; role innych klientów pomija, a scopes trafiają do atrybutu `scope`. `KeycloakAuthenticator` przyjmuje `BearerToken` i odrzuca inne poświadczenia. `KeycloakTestRealm` dalej podpisuje tokeny z rolami realmu i klientów, bo opisuje token Keycloaka, a nie model rdzenia.

## Konsekwencje

- Rola realmu i rola klienta aplikacji o tej samej nazwie są dla aplikacji jedną rolą.
- `AccessPolicy` i `PermissionResolver` decydują na `Principal`, przed mapperem; uprawnienia z magazynu aplikacji liczy własny `PermissionResolver`.
- Jeden bean `Authenticator` obsługuje wszystkie rodzaje poświadczeń aplikacji; kilku dostawców łączy aplikacja we własnym uwierzytelniaczu.
