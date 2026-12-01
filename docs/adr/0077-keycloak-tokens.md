# 0077: Moduł keycloak: lokalna walidacja tokenów i plan przeniesienia Admin API

- Status: proponowana
- Data: 2026-12-02
- Task: COILIX-00042 (krok 1)
- Rozwija: 0072 (projekt modułów web, security, cache i JSON), 0073 (model autoryzacji)

## Kontekst

ADR 0072 ustalił Keycloak jako moduł funkcji implementujący `Authenticator` z `11_security`: walidacja JWT lokalnie kluczami JWKS, wiele realmów z listy dozwolonych. Wzorem walidacji są `KeycloakTokenAuthService`, `KeycloakJwtService`, `KeycloakJwksService` i `KeycloakAuthInfoMapper` z bulldozera, a klienta Admin API biblioteka `pawelwojcik7/keycloak` (`org.optimus:keycloak` 1.9.1: około 6 tys. linii kodu i 150 modeli na pekko-http, `F[_]` i implicits). Opiekun zapytał, czy nie przenieść pełnego API tej biblioteki do Coilix i zrezygnować z osobnego projektu.

## Decyzja

- **Pełne Admin API przechodzi do Coilix**, a biblioteka `pawelwojcik7/keycloak` zostaje wycofana, gdy bulldozer przejdzie na Coilix. Biblioteka stoi na pekko-http i tagless final, czyli na tym, co ADR 0043 usuwa z frameworka, a dwa klienty tego samego API to podwójne utrzymanie. Przenosimy koncepcje (podział na serwisy, `EitherT` z typem błędu, cache tokena serwisowego, redakcja sekretów), nie kod.
- **Dwa moduły.** `33_keycloak` (moduł funkcji, grupa wydań `keycloak`) zależy tylko od rdzenia (`security`, `cache`), nimbus-jose-jwt 10.11 i klienta Ember, więc walidacja tokenów nie ciągnie JSON-a. Klient Admin API powstanie w kolejnym kroku jako moduł integracyjny `keycloak-admin` zależny od `keycloak` i `json` (modele z `derives JsonObject`), bo moduły funkcji nie zależą od siebie nawzajem.
- **Wybór realmu po dokładnym `iss`.** `coilix.keycloak.realms.<nazwa>.issuer` to pełny issuer, a nie fragment ścieżki `/realms/` jak w bulldozerze. `iss` czytany przed weryfikacją tylko wybiera realm; token innego wystawcy jest odrzucany bez odczytu kluczy.
- **Sprawdzenia** (`KeycloakTokenVerifier`): algorytm z listy `algorithms` (domyślnie `RS256`, chroni przed podmianą algorytmu), klucz po `kid` (klucze `use=enc` odrzucone), podpis przez `DefaultJWSVerifierFactory`, wymagany `exp` (bulldozer go nie wymagał), `nbf` z `clock-skew`, opcjonalny `audience` realmu. Czas z `IO.realTimeInstant`, więc testy idą pod `TestControl`.
- **Klucze** (`CachedRealmKeys`) w cache `keycloak-keys` z `10_cache`: deduplikacja ładowania z `getOrLoad`; nieznany `kid` czyta klucze ponownie, najwyżej raz na `keys-refresh-interval`, żeby zmyślone `kid` nie zasypały Keycloaka. `JwksSource` czyta `jwks-uri` po HTTP (Ember), z classpath albo z pliku.
- **Zwalidowane tokeny** w cache `keycloak-tokens` pod skrótem SHA-256 tokenu (bulldozer trzymał surowy token), z czasem życia do `exp`. Odrzucone tokeny nie są zapamiętywane.
- **Mapowanie** (`KeycloakClaimsMapper`) na `Principal`: `sub`, `preferred_username`, role realmu i klientów, `scope`, `locale` i atrybuty (`realm`, e-mail, imię, nazwisko, `sid`, `azp`). Token bez `sub` jest odrzucany: test z Keycloakiem 26.8 pokazał, że klient `admin-cli` dostaje lekkie tokeny bez `sub` i ról, które trzeba introspektować, a nie mapować na pusty principal.
- **Punkty rozszerzeń** jak w `security`: beany `JwksSource`, `TokenVerifier` i `ClaimsMapper` z `@ConditionalOnMissingBean`. `KeycloakAuthenticator` zastępuje `NoAuthenticator` tym samym mechanizmem.
- **`Unavailable` to 503** w `web` (`web.authentication-unavailable`), a nie 401, żeby klient nie porzucał ważnego tokenu, gdy kluczy nie da się odczytać.
- **`KeycloakTestRealm`** w kodzie głównym modułu (jak `WebTestClient` w `web`) podpisuje tokeny o kształcie tokenów Keycloaka dla testów aplikacji bez Keycloaka.
- **Testy integracyjne** z Keycloakiem 26.8.2 w kontenerze (testcontainers-keycloak 4.4.1, tylko w testach); bez Dockera są pomijane przez `assume`.

## Konsekwencje

- Aplikacja z `coilix-keycloak` na classpath przyjmuje tokeny tylko z realmów w `coilix.keycloak.realms`; bez wpisów odrzuca wszystkie tokeny, tak jak `NoAuthenticator`.
- Demo zastępuje własny `StaffBadges` modułem keycloak z kluczami z classpath, a test demo podpisuje tokeny stałym kluczem z zasobów testu.
- Kolejne kroki COILIX-00042: rdzeń klienta Admin API (Ember, tokeny serwisowe, błędy, redakcja), serwisy realmów, użytkowników, ról i grup, potem pozostałe obszary biblioteki; po nich bulldozer może porzucić `org.optimus:keycloak`.
- Obrazy logowania i motywy (`keycloak-image` w bulldozerze) nie są częścią frameworka.
