# COILIX-00056: Decyzja o dostępie na typie użytkownika aplikacji

## Cel

Reguły dostępu endpointów sprawdza się na użytkowniku aplikacji z jego mappera, a nie na `Principal`, więc role i uprawnienia zbudowane dla żądania decydują o dostępie. Decyzje opisuje ADR 0099.

## Stan obecny

- Po COILIX-00055 `AccessPolicy` i `PermissionResolver` decydują na `Principal`, przed mapperem.

## Zakres

1. `SecuredUser` (`roles`, `grants`) i `PrincipalUser` z `PermissionIndex.userOf`.
2. `AccessPolicy.decide` i `PermissionResolver.permissions` na `SecuredUser`; `DefaultAccessPolicy` z rolami składowymi, uprawnieniami ról, `grants` i opcjonalnym resolverem; usunięcie `RolePermissionResolver`.
3. `web`: typ decyzji z parametru `@Context`, `Endpoint[U]` z `subject`, `secured` i `handle(call, user)`, mapper przed polityką, błędy kompilacji dla typu bez `SecuredUser` i dla kilku typów.
4. Demo (`WorkshopStaff` jako `SecuredUser`, zamykanie zleceń przez lidera zmiany z `grants`), przewodniki EN/PL, changelogi.

## Kryteria akceptacji

- Endpoint z `@Context user: A` przepuszcza użytkownika z uprawnieniem w `grants` mimo braku roli, a odmawia bez niego; mapper woła się raz.
- Endpoint bez użytkownika aplikacji działa na rolach `Principal` jak wcześniej.
- Typ bez `SecuredUser` i dwa typy użytkownika w endpoincie nie kompilują się.
