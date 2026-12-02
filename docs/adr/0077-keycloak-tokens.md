# 0077: Moduł keycloak: lokalna walidacja tokenów i plan klienta Admin API

- Status: proponowana
- Data: 2026-12-02
- Task: COILIX-00042 (krok 1)
- Rozwija: 0072 (projekt modułów web, security, cache i JSON), 0073 (model autoryzacji)

## Kontekst

ADR 0072 ustalił Keycloak jako moduł funkcji implementujący `Authenticator` z `11_security`: walidacja JWT lokalnie kluczami JWKS, wiele realmów z listy dozwolonych. Aplikacje, które zarządzają Keycloakiem (konta, role, klienci), potrzebują też klienta Admin REST API, a osobna biblioteka na innym modelu efektów (pekko-http, tagless final) dublowałaby to, co ADR 0043 usuwa z frameworka.

## Decyzja

- **Pełne Admin API w Coilix**: klient Admin REST API na `IO` w osobnym module (podział na serwisy, `EitherT` z typem błędu, cache tokena serwisowego, redakcja sekretów), żeby aplikacje nie potrzebowały osobnej biblioteki.
- **Dwa moduły.** `33_keycloak` (moduł funkcji, grupa wydań `keycloak`) zależy tylko od rdzenia (`security`, `cache`), nimbus-jose-jwt 10.11 i klienta Ember, więc walidacja tokenów nie ciągnie JSON-a. Klient Admin API powstanie w kolejnym kroku jako moduł integracyjny `keycloak-admin` zależny od `keycloak` i `json` (modele z `derives JsonObject`), bo moduły funkcji nie zależą od siebie nawzajem.
- **Wybór realmu po dokładnym `iss`.** `coilix.keycloak.realms.<nazwa>.issuer` to pełny issuer, a nie fragment ścieżki `/realms/`. `iss` czytany przed weryfikacją tylko wybiera realm; token innego wystawcy jest odrzucany bez odczytu kluczy.
- **Sprawdzenia** (`KeycloakTokenVerifier`): algorytm z listy `algorithms` (domyślnie `RS256`, chroni przed podmianą algorytmu), klucz po `kid` (klucze `use=enc` odrzucone), podpis przez `DefaultJWSVerifierFactory`, wymagany `exp`, `nbf` z `clock-skew`, opcjonalny `audience` realmu. Czas z `IO.realTimeInstant`, więc testy idą pod `TestControl`.
- **Klucze** (`CachedRealmKeys`) w cache `keycloak-keys` z `10_cache`: deduplikacja ładowania z `getOrLoad`; nieznany `kid` czyta klucze ponownie, najwyżej raz na `keys-refresh-interval`, żeby zmyślone `kid` nie zasypały Keycloaka. `JwksSource` czyta `jwks-uri` po HTTP (Ember), z classpath albo z pliku.
- **Zwalidowane tokeny** w cache `keycloak-tokens` pod skrótem SHA-256 tokenu (nie surowy token), z czasem życia do `exp`. Odrzucone tokeny nie są zapamiętywane.
- **Mapowanie** (`KeycloakClaimsMapper`) na `Principal`: `sub`, `preferred_username`, role realmu i klientów, `scope`, `locale` i atrybuty (`realm`, e-mail, imię, nazwisko, `sid`, `azp`). Token bez `sub` jest odrzucany: test z Keycloakiem 26.8 pokazał, że klient `admin-cli` dostaje lekkie tokeny bez `sub` i ról, które trzeba introspektować, a nie mapować na pusty principal.
- **Punkty rozszerzeń** jak w `security`: beany `JwksSource`, `TokenVerifier` i `ClaimsMapper` z `@ConditionalOnMissingBean`. `KeycloakAuthenticator` zastępuje `NoAuthenticator` tym samym mechanizmem.
- **`Unavailable` to 503** w `web` (`web.authentication-unavailable`), a nie 401, żeby klient nie porzucał ważnego tokenu, gdy kluczy nie da się odczytać.
- **`KeycloakTestRealm`** w kodzie głównym modułu (jak `WebTestClient` w `web`) podpisuje tokeny o kształcie tokenów Keycloaka dla testów aplikacji bez Keycloaka.
- **Testy integracyjne** z Keycloakiem 26.8.2 w kontenerze (testcontainers-keycloak 4.4.1, tylko w testach); bez Dockera są pomijane przez `assume`.

## Konsekwencje

- Aplikacja z `coilix-keycloak` na classpath przyjmuje tokeny tylko z realmów w `coilix.keycloak.realms`; bez wpisów odrzuca wszystkie tokeny, tak jak `NoAuthenticator`.
- Demo zastępuje własny `StaffBadges` modułem keycloak z kluczami z classpath, a test demo podpisuje tokeny stałym kluczem z zasobów testu.
- Kolejne kroki COILIX-00042: rdzeń klienta Admin API (Ember, tokeny serwisowe, błędy, redakcja), serwisy realmów, użytkowników, ról i grup, potem pozostałe obszary Admin API.
- Obrazy logowania i motywy Keycloaka nie są częścią frameworka.
