# 0087: Introspekcja lekkich tokenów Keycloaka

- Status: proponowana
- Data: 2026-12-02
- Task: COILIX-00042 (krok 5, część 7)
- Rozwija: 0077 (lokalna walidacja tokenów Keycloaka)

## Kontekst

Klient Keycloaka z opcją *Always use lightweight access token* dostaje tokeny bez `sub`, ról, `aud` i danych profilu (zostają `iss`, `exp`, `iat`, `jti`, `typ`, `azp`, `sid`, `scope`). Moduł `keycloak` sprawdzał tokeny tylko lokalnie, więc taki token odrzucał. Sprawdzenie na Keycloaku 26.8.2 pokazało, że:

- endpoint introspekcji (`<issuer>/protocol/openid-connect/token/introspect`, RFC 7662) zwraca pełne claims z `active: true` klientowi poufnemu uwierzytelnionemu przez Basic,
- Keycloak introspektuje tylko dla klienta będącego odbiorcą tokenu (mapper audience z *Add to token introspection*), inaczej odpowiada `active: false`,
- po wylogowaniu sesji odpowiedź to `active: false`, a issuer tokenu musi odpowiadać adresowi, pod którym pytamy.

## Decyzja

- **`coilix.keycloak.realms.<name>.introspection`** (`KeycloakIntrospectionSettings`: `client-id`, `client-secret` jako `Secret`, opcjonalnie `uri`) włącza introspekcję realmu; `KeycloakRealm.introspection` trzyma rozwiązany `RealmIntrospection`.
- **`KeycloakTokenVerifier`** sprawdza lokalnie realm, algorytm, podpis i czas jak dotąd, a dla tokenu bez `sub` w realmie z introspekcją pyta `TokenIntrospector` i bierze jego claims (z tym samym `iss`) do sprawdzenia odbiorcy i do `ClaimsMapper`. Pełny token i realm bez introspekcji nie wywołują żądania.
- **`TokenIntrospector`** z domyślnym `HttpTokenIntrospector` na kliencie Ember (`@ConditionalOnMissingBean`): `active: false` to `InvalidCredentials` (`401`), błąd połączenia, odmowa klienta i odpowiedź spoza JSON to `Unavailable` (`503`).
- Principal zostaje w cache `keycloak-tokens` do wygaśnięcia tokenu, więc Keycloak jest pytany raz na token; wylogowanie po pierwszym użyciu tokenu nie odbiera go przed `exp`, tak jak przy tokenach pełnych.
- `KeycloakTestRealm.lightweightToken` podpisuje lekki token do testów.

## Konsekwencje

- `KeycloakTokenVerifier` ma nowy parametr `introspector`, a `KeycloakRealm` i `KeycloakRealmSettings` nowe pola; moduł nie był jeszcze wydany.
- Krok 5 COILIX-00042 jest skończony; dalej przewodnik migracji z biblioteki, przejście bulldozera i archiwizacja biblioteki (krok 6).
