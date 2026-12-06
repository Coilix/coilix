# 0099: Decyzja o dostępie na typie użytkownika aplikacji

- Status: proponowana
- Data: 2026-12-06
- Task: COILIX-00056
- Rozwija: 0073 (model autoryzacji), 0098 (bezpieczeństwo niezależne od dostawcy)

## Kontekst

Po ADR 0098 endpoint dostaje użytkownika aplikacji z `PrincipalMapper[A]`, ale `AccessPolicy` i `PermissionResolver` decydowały na `Principal`, przed mapperem. Role i uprawnienia z magazynu aplikacji, organizacja z nagłówka czy blokada konta nie wchodziły do decyzji, chyba że resolver doczytał je drugi raz.

## Decyzja

- **Typ decyzji per endpoint, z parametru `@Context`**: endpoint, który bierze użytkownika aplikacji (`A` albo `Option[A]`), jest sprawdzany na nim; endpoint bez takiego parametru na `Principal`. Dwa różne typy użytkownika w jednym endpoincie nie kompilują się. Adnotację typu decyzji odrzuciliśmy: typ wynika wprost z sygnatury.
- **`SecuredUser`**: trait z `roles: Set[Role]` (obiekty ról aplikacji, więc literówka się nie kompiluje) i `grants: Set[Permission]` (domyślnie puste). Typ z `@Context` musi go rozszerzać, inaczej błąd kompilacji. `Principal` zamienia się na `PrincipalUser` z rolami aplikacji, które ma (`PermissionIndex.userOf`).
- **Kolejność w żądaniu**: poświadczenia i `Principal` → mapper typu endpointu raz (odmowa: `401`/`403`/`503`) → `AccessPolicy` na `SecuredUser` → odczyt treści → wywołanie, które dostaje tę samą wartość. `Endpoint[U]` niesie `subject`, `secured` i `handle(call, user)`, więc wartość przechodzi bez rzutowań.
- **Jedna wymienialna `AccessPolicy`** na `SecuredUser`: domyślna liczy role z rolami składowymi, uprawnienia ról i `grants`, a o brakujące uprawnienia pyta opcjonalny `PermissionResolver`. Logikę zależną od typu aplikacja robi dopasowaniem we własnej polityce. `RolePermissionResolver` i bean `permissionResolver` znikają.

## Konsekwencje

- Całe wzbogacanie użytkownika robi mapper raz na żądanie, także to, co zależy od żądania.
- Polityka aplikacji widzi pełny typ użytkownika, ale po dopasowaniu, a nie przez parametr typu: jeden bean obsługuje wszystkie typy.
- Kontrole poza regułami (np. czy użytkownik jest właścicielem zasobu) zostają w kodzie operacji.
