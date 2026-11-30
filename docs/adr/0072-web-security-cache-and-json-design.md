# 0072: Projekt modułów web, security, cache i JSON

- Status: proponowana
- Data: 2026-12-01
- Taski: COILIX-00023, COILIX-00024, COILIX-00040, COILIX-00041, COILIX-00042
- Zastępuje: część ADR 0015 o silniku HTTP i stylu wykonania (Jetty, wątki blokujące, `ResponseEffect` dla wielu efektów)
- Rozwija: 0042, 0043 (`IO`, `Resource`, fs2), 0050 (błędy typowane w `EitherT`), 0066 (statyczne grupy podów)

## Kontekst

Szkice COILIX-00023 i COILIX-00024 z 2026-11-18 powstały przed przejściem runtime na `IO` i fs2 i zakładały Jetty, wątek na żądanie, `Future`/`ZIO`/`F[_]` oraz klienta przez `java.lang.reflect.Proxy`. Bulldozer, który przejdzie na Coilix, ma warstwę HTTP na pekko-http z GraphQL i WebSocketem, walidację tokenów Keycloaka z JWKS, model ról i uprawnień w kodzie (z wyłączonym egzekwowaniem) oraz cache z implicits. Opiekun przeszedł z nami projekt 2026-12-01.

## Decyzja

### HTTP (`web`)

- **Kontrakt to trait z adnotacjami Scali**, czytanymi makrem `HttpEndpoints.derived`; endpointy wystawia tylko bean z `@Controller`. Serwer to http4s z Emberem na runtime `IO` aplikacji. Moduł jest ogólnym HTTP, a GraphQL to zwykły endpoint na nim. Klient z kontraktu i OpenAPI przyjdą później, ale makro od razu zbiera opis endpointów.
- **Typy zwracane**: `EitherT[IO, E, Response[A]]`, `IO[Response[A]]`, `IO[A]` (200), `IO[Unit]` (204).
- **Błędy**: `E <: HttpError` albo `ErrorConverter[E]` wskazany `@ErrorConverter[X]` nad endpointem albo traitem, sprawdzany przy kompilacji; kolejność endpoint → API → globalny bean → 500. 500 ma `errorId` z logu i bez szczegółów wyjątku, chyba że `coilix.web.errors.include-details`. Komunikaty z kluczem i argumentami; język z `Accept-Language` (BCP 47), potem z `locale` zalogowanego użytkownika, potem angielski; logi zawsze po angielsku.
- **Parametry**: `@Path`, `@Query`, `@Header` przez `ParamDecoder`, `@Body` przez `BodyReader`, walidacja tylko z `@Valid`, `@Context` dla wartości z kontekstu żądania; identyfikator żądania w `IOLocal`/MDC.
- **Filtry**: `HttpFilter` jako beany z `@Order` plus furtka na `Middleware` http4s. Wbudowane: uwierzytelnianie i autoryzacja, CORS z configu, identyfikator żądania (`traceparent`, `X-Request-Id`), log dostępu z maskowaniem `Authorization`, `Cookie`, `Set-Cookie`.
- **Port zarządzania** z liveness i readiness z `09_diagnostics`, także na podach bez API (pody procesorów), wyłączalny w całości. Endpoint i trait API wyłączalne z configu. Zamykanie: readiness `Down`, `drain-delay`, czekanie na żądania do `shutdown-timeout`. Błąd fatalny do `FatalErrorHandler`.
- **Testy**: klient w pamięci na `HttpApp` w testkicie.
- **Strumienie** (`Stream` jako ciało, SSE, NDJSON, `@WebSocket`) w osobnym kroku po JSON, przed GraphQL.

### Bezpieczeństwo (`11_security`, `keycloak`)

- **Model w rdzeniu `11_security`** bez zależności zewnętrznych: `Principal` z `PrincipalMapper[A]`, role i uprawnienia jako kod (`Role` z kompozytami, `SecuredResource`, `Permission`, indeks), adnotacje `@Public`, `@RolesAllowed(Rola)`, `@Requires(Uprawnienie)` z obiektami, SPI `PermissionResolver` (domyślnie z ról tokenu, aplikacja wpina np. przypisania do organizacji) i SPI `Authenticator`. Egzekwowanie jest w modułach funkcji (filtr w `web`, pola w GraphQL), więc żaden z nich nie potrzebuje modułu integracyjnego. Pusty moduł funkcji `22_security` znika.
- **Domyślna odmowa**: endpoint bez `@Public` wymaga uwierzytelnienia.
- **Keycloak** jako moduł funkcji implementujący `Authenticator`: walidacja JWT lokalnie kluczami JWKS jak w bulldozerze, wiele realmów z listy dozwolonych w configu, role realmu i klienta aplikacji. Przypisania, kontekst organizacji i zakres danych zostają w aplikacji.

### Cache (`10_cache`)

- **Moduł rdzenia na Caffeine** (bez Scaffeine): API na `IO` z deduplikacją ładowania, nazwane cache z `coilix.caches.<nazwa>`, zegar cats-effect. Potem `@Cacheable` i `@CacheEvict` przez proxy jak `@Async`.

### JSON (`json`, `web-circe`)

- **Hierarchia uchwytów z implicits**: `EncoderObject`, `DecoderObject`, `JsonObject` w `json` (circe), `InputObject`, `OutputObject`, `ValueObject` w module GraphQL. Składnia `derives <Uchwyt>`, a przy zmianach kształtu companion `extends <Uchwyt>[A]` z `Shape` z `common`. `Secret` ma tylko decoder.

### Kolejność

`11_security` → szkielet `web` z egzekwowaniem → `json`/`web-circe` → `10_cache` → `keycloak` → strumienie, potem `Shape`, `@Cacheable`, OpenAPI i GraphQL.

## Konsekwencje

- Kontrakt HTTP, role i uprawnienia są sprawdzane przy kompilacji, a nie przy żądaniu; adnotacje Scali nie są widoczne dla refleksji Javy, więc narzędzia (OpenAPI, IntelliJ) korzystają z opisu zbieranego przez makro.
- Endpointy są domyślnie zamknięte od pierwszego PR `web`, bo `11_security` powstaje przed nim.
- Rdzeń dostaje zależność Caffeine (`10_cache`); to mała biblioteka Apache-2.0 bez zależności.
- Krok 10 COILIX-00026 (sterowanie procesorami w grupie przez `ClusterClient`) czeka na realnego odbiorcę (pod API albo operator, COILIX-00039), bo przy statycznych grupach bez reshardingu nie ma kogo obsłużyć.
