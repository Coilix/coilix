# 0073: Model autoryzacji w rdzeniu

- Status: proponowana, częściowo zastąpiona przez [0098](0098-provider-neutral-security.md) (ogólny `Principal`, role bez źródła, otwarte `Credentials`)
- Data: 2026-12-01
- Task: COILIX-00040
- Rozwija: 0072 (projekt modułów web, security, cache i JSON), 0018 (zakresy numerów modułów)

## Kontekst

ADR 0072 umieścił model autoryzacji w nowym module rdzenia `11_security`, żeby `web`, GraphQL i inne moduły funkcji egzekwowały go bez modułów integracyjnych. Model to role jako case objecty z kompozytami, zasoby z uprawnieniami i indeks ról. Ten ADR zapisuje decyzje, które zapadły przy implementacji.

## Decyzja

- **Moduł `11_security`** (projekt sbt `security`, grupa wydań `core`) zależy tylko od `context`, rejestruje beany przez `SecurityModule` i zastępuje pusty moduł funkcji `22_security`, a grupa wydań `security` znika.
- **Role** to trait `Role` z `name` (nazwa u dostawcy tożsamości), `source` (`RoleSource.Realm` domyślnie albo `Client`, czyli role klienta z `coilix.security.client-id`), `permissions` i `composites`. Aplikacja rejestruje je beanem `RoleCatalog`; dwie role tego samego źródła z tą samą nazwą przerywają start.
- **Nieznane nazwy ról z tokenu są pomijane**, a nie są błędem: tokeny Keycloaka zawsze niosą role domyślne (`offline_access`, `uma_authorization`), których aplikacja nie musi znać.
- **`SecuredResource`** to klasa abstrakcyjna z kluczem, rozszerzana obiektem aplikacji, który tworzy swoje `Permission` (`zasób:akcja`) przez `permission(akcja)`.
- **Adnotacje Scali** `@Public`, `@RolesAllowed(Role*)` i `@Requires(Permission*)` czyta makro `AccessRules.of[T]` przy kompilacji: argumenty to drzewa obiektów, więc string albo zły typ nie kompiluje się. Adnotacja metody zastępuje tę samą adnotację typu (osobno role i uprawnienia), a metoda z własnymi wymaganiami nie jest publiczna w publicznym typie. Brak adnotacji to `AccessRule.authenticated` (domyślna odmowa).
- **`AccessPolicy`** (`DefaultAccessPolicy`) decyduje: publiczne → `Granted`, bez użytkownika → `Unauthenticated`, inaczej potrzebna jedna z ról (z kompozytami) i wszystkie uprawnienia z `PermissionResolver`, który jest pytany tylko przy regule z uprawnieniami; brak to `Forbidden` z brakującymi rolami i uprawnieniami.
- **SPI** z `@ConditionalOnMissingBean`: `PermissionResolver` (domyślnie `RolePermissionResolver`), `AccessPolicy` i `Authenticator` (domyślnie `NoAuthenticator`, który odrzuca wszystko, więc bez modułu tożsamości działają tylko operacje publiczne). `PrincipalMapper[A]` jest kontraktem dla `web`. `Credentials.toString` nie zdradza tokenu.

## Konsekwencje

- `web` (COILIX-00023) i GraphQL biorą reguły z `AccessRules` i decyzje z `AccessPolicy`, a `keycloak` (COILIX-00042) daje `Authenticator`.
- Przypisania do organizacji i zakres danych aplikacji wchodzą przez własny `PermissionResolver` z `AccessContext`.
- Przeciążone metody dzielą jedną regułę po nazwie (ostatnia wygrywa), bo `AccessRules.of` zwraca mapę po nazwie metody.
