# COILIX-00023: Moduł HTTP (`web`)

> Krok 1 zrobiony (ADR 0074). Projekt uzgodniony z opiekunem 2026-12-01 (ADR 0072). Zastępuje szkic z 2026-11-18, który zakładał Jetty, wątki blokujące i `F[_]`. Moduł korzysta z modelu autoryzacji z COILIX-00040 i z JSON z COILIX-00024.

## Cel

Aplikacja wystawia ogólne endpointy HTTP przez trait z adnotacjami, który jest kontraktem. Kontrolerem jest bean z `@Controller`, który ten trait implementuje. Błędy, które da się wykryć przy kompilacji (brak kodeka ciała, brak dekodera parametru, niezgodna ścieżka, brak obsługi typu błędu), kończą kompilację. GraphQL (COILIX-00025) to zwykły endpoint na tym module, a nie osobny mechanizm. Moduł zastępuje warstwę `http` bulldozera na pekko-http.

## Stan obecny

- `21_web` jest pusty, moduł jest opcjonalny i podłącza się przez `CoilixModule` (COILIX-00010).
- Runtime Coilix jest na `IO`, `Resource` i fs2 (ADR 0042, 0043), a błędy przewidywalne są typowane w `EitherT` (ADR 0050).
- Są typy wartości (`@ValueType`), enumy (`@Enumerated`), `Validator`, `EditOption` i `Secret` (COILIX-00022), zdrowie aplikacji (`09_diagnostics`) i `FatalErrorHandler` (COILIX-00030).
- Bulldozer ma moduł `http` na pekko-http z GraphQL i WebSocketem. Jego inicjatywy pokazują braki do uniknięcia: CORS zahardkodowany na `localhost:4200` (`INIT-…-CORS`), log żądań z nagłówkami `Authorization` i `Cookie` (`INIT-…-HTTPLOG`, P0), `System.exit(1)` w obsłudze wyjątku i brak wyłączania endpointów (`INIT-…-HTTPREST`).

## Zakres

### 1. Kontrakt i kontroler

```scala
@HttpApi("/vehicles")
@ErrorConverter[VehicleErrors]
trait VehicleApi {
  @Get("/{vin}")
  @Requires(Vehicles.Read)
  def find(@Path vin: Vin, @Context user: FleetUser): EitherT[IO, VehicleError, Response[Vehicle]]

  @Post("")
  @ErrorConverter[RegistrationErrors]
  def register(@Body @Valid command: RegisterVehicle): EitherT[IO, RegistrationError, Response[Vehicle]]

  @Get("")
  @Public
  def list(@Query model: Option[String]): IO[List[Vehicle]]
}

@Controller
case class VehicleController(registry: VehicleRegistry) extends VehicleApi { ... }
```

- Adnotacje są adnotacjami Scali (`StaticAnnotation`) w module `web` i czyta je makro przy kompilacji, jak `@ProtoNumber`. Mogą więc przyjmować typy i obiekty, np. `@ErrorConverter[X]` albo `@Requires(Vehicles.Read)`.
- Endpointy wystawia tylko bean z `@Controller`. Inna implementacja traitu, np. stub w teście albo przyszły klient, ich nie wystawia. Dwa kontrolery tego samego traitu to błąd startu, chyba że rozstrzyga `@Primary` albo profil.
- `HttpEndpoints.derived` (makro) dla traitu sprawdza parametry, kodeki, zmienne ścieżki, typy błędów i unikalność tras. Wynikiem jest dispatcher bez refleksji przy obsłudze żądania. Makro zbiera też opis endpointów (ścieżki, typy, statusy), z którego skorzysta OpenAPI.

### 2. Parametry

- `@Path`, `@Query` (także `Option[T]` i `List[T]`) i `@Header` przez `ParamDecoder[T]`. Dla `@ValueType` i `@Enumerated` makro tworzy go samo.
- `@Body` przez `BodyReader[T]` (JSON z COILIX-00024), a walidacja ciała tylko z `@Valid` i `given Validator[T]`. Naruszenia dają 400 Problem Details z listą `violations` (ścieżka pola, kod, argumenty).
- `@Context T`: wartość z kontekstu żądania, np. `Principal` z COILIX-00040 albo typ aplikacji z `PrincipalMapper[T]`. Makro wymaga dostawcy typu.

### 3. Typy zwracane i `Response`

| Sygnatura | Odpowiedź |
|---|---|
| `EitherT[IO, E, Response[A]]` | `Right`: odpowiedź; `Left`: błąd przez `HttpError` albo konwerter |
| `IO[Response[A]]` | pełna kontrola nad statusem i nagłówkami |
| `IO[A]` | 200 z ciałem |
| `IO[Unit]` | 204 |

`Response[A]` niesie status, nagłówki i opcjonalne ciało zapisywane przez `BodyWriter[A]` z negocjacją `Accept` (406 bez dopasowania).

### 4. Błędy

- Błąd `E <: HttpError` zna swój status i treść Problem Details (RFC 9457).
- Błąd domenowy, który o HTTP nie wie, mapuje konwerter `ErrorConverter[E]` (bean, może mieć zależności). Wskazuje go `@ErrorConverter[X]` nad endpointem albo traitem API, a makro sprawdza, że obsługuje `E`.
- Kolejność: konwerter endpointu, konwerter API, globalny bean `ErrorConverter`, a na końcu 500.
- Błąd nieobsłużony i wyjątek w `IO` dają 500 Problem Details z ogólnym komunikatem i `errorId`, tym samym co w logu z pełnym wyjątkiem. Klasa i komunikat wyjątku trafiają do odpowiedzi tylko z `coilix.web.errors.include-details: true` (np. profil `dev`). Błąd fatalny idzie do `FatalErrorHandler`.
- Każdy komunikat ma klucz i argumenty (jak `Violation`) i domyślny tekst angielski. Język wybiera wołający: `Accept-Language` (tagi BCP 47, RFC 9110), potem claim `locale` zalogowanego użytkownika, potem angielski. Odpowiedź ma `Content-Language` i `Vary: Accept-Language`. Tłumaczenia dostarcza COILIX-00034, a logi są zawsze po angielsku.

### 5. Filtry i kontekst żądania

- `HttpFilter` jako bean z `@Order`, zawężalny do ścieżek albo traitów API: `filter(request, next): IO[HttpResponse]`. Furtka dla niskopoziomowych rzeczy: bean z `Middleware` http4s.
- Wbudowane filtry: uwierzytelnianie i autoryzacja (COILIX-00040, COILIX-00042), CORS z `coilix.web.cors`, identyfikator żądania (z `traceparent` W3C albo `X-Request-Id`, inaczej generowany) w MDC przez `IOLocal`, w nagłówku odpowiedzi i w `errorId`, log dostępu, który zawsze maskuje `Authorization`, `Cookie`, `Set-Cookie` i nagłówki z configu.
- Bezpieczeństwo: domyślna odmowa. Endpoint bez `@Public` wymaga uwierzytelnienia, a `@RolesAllowed` i `@Requires` nad endpointem albo traitem dokładają role i uprawnienia (COILIX-00040). 401 i 403 jako Problem Details.

### 6. Serwer, port zarządzania i cykl życia

- http4s z serwerem Ember na runtime `IO` aplikacji, `coilix.web.host`, `coilix.web.port`.
- Osobny serwer zarządzania na `coilix.web.management.port` z `/health/liveness` i `/health/readiness` z `09_diagnostics` (także `ProcessingHealth`), później z metrykami i OpenAPI. Działa też na podach bez żadnego `@HttpApi` (pody procesorów) i poza polityką bezpieczeństwa API. Całe API zarządzania wyłącza się kluczem, np. przy lokalnym uruchomieniu z IntelliJ.
- Pojedynczy endpoint albo cały trait API można wyłączyć z configu.
- Zamykanie: readiness przechodzi w `Down`, po `drain-delay` serwer przestaje przyjmować połączenia i czeka na trwające żądania do `shutdown-timeout`.

### 7. Testy

Testkit daje klienta w pamięci na `HttpApp` kontekstu: żądania przechodzą przez filtry, routing, błędy i JSON bez otwierania portu.

## Proponowany projekt

| Moduł | Poziom | Zawartość |
|---|---|---|
| `web` | funkcja | adnotacje, `HttpEndpoints` (makro), `Response`, `HttpError`, `ErrorConverter`, `ParamDecoder`, `BodyReader`/`BodyWriter`, `HttpFilter`, serwer Ember, port zarządzania, egzekwowanie autoryzacji z `11_security` |
| `web-circe` | integracja | most JSON z COILIX-00024 |
| `testkit` | rdzeń (testy) | klient w pamięci |

## Kroki (osobne PR-y, kolejność z ADR 0072)

1. Szkielet `web`: kontrakt, makro, cztery formy zwracane, błędy z `errorId`, filtry, autoryzacja z COILIX-00040 i domyślna odmowa, serwer i port zarządzania, wyłączanie endpointów, testkit. Ciała jako tekst albo bajty. Zrobiony (ADR 0074); `PrincipalMapper` w `@Context` i dekodery `@ValueType` przechodzą do następnych kroków.
2. JSON przez `web-circe` (COILIX-00024 krok 1) i `@Valid`.
3. Strumienie: `Stream[IO, A]` jako ciało (SSE, NDJSON) i `@WebSocket`, przed GraphQL.
4. Później: klient HTTP z kontraktu, OpenAPI (osobny moduł, `/openapi.json` na porcie zarządzania).

## Kryteria akceptacji

1. Demo wystawia endpointy z kontraktu-traitu przez kontroler z `@Controller` i woła je klientem testkitu.
2. Brak kodeka dla `@Body`, brak `ParamDecoder` dla parametru, niezgodna zmienna ścieżki, podwójna trasa i typ błędu bez `HttpError` ani konwertera dają błąd kompilacji (testy przez `compileErrors`).
3. Konwerter endpointu ma pierwszeństwo przed konwerterem API, a błąd bez konwertera daje 500 z `errorId` bez szczegółów wyjątku, chyba że jest `include-details`.
4. Endpoint bez `@Public` odpowiada 401 bez uwierzytelnienia, a bez wymaganej roli albo uprawnienia 403.
5. Port zarządzania odpowiada na liveness i readiness, także bez żadnego kontrolera, i da się go wyłączyć.
6. Log dostępu nie zawiera wartości `Authorization` ani `Cookie`, a CORS bierze dozwolone origin z configu.
7. Zamknięcie kontekstu najpierw zgłasza readiness `Down`, potem czeka na trwające żądania do limitu.
8. `web` jest wyłączalny kluczem `coilix.modules.web.enabled` i nie łamie `checkModuleLayers`.

## Poza zakresem

- JSON i opis kształtu (COILIX-00024), GraphQL (COILIX-00025), JWT i Keycloak (COILIX-00042).
- Klient z kontraktu i OpenAPI (krok 4), zasięgi request i session.

## Ryzyka i otwarte pytania

- Makro czytające adnotacje Scali z parametrów metod traitu i argumenty-obiekty (`@Requires(Vehicles.Read)`): potwierdzić w prototypie kroku 1.
- Zawężanie `HttpFilter` do ścieżek i traitów: dokładna forma do ustalenia w kroku 1.
