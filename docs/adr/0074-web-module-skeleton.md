# 0074: Szkielet modułu web

- Status: proponowana
- Data: 2026-12-01
- Task: COILIX-00023 (krok 1)
- Rozwija: 0072 (projekt modułów web, security, cache i JSON), 0073 (model autoryzacji w rdzeniu)

## Kontekst

ADR 0072 ustalił kształt modułu `web`: kontrakt jako trait z adnotacjami, http4s z Emberem, cztery formy zwracane, błędy przez `HttpError` i konwertery, port zarządzania, domyślna odmowa i klient testowy w pamięci. Ten ADR zapisuje decyzje, które zapadły przy implementacji pierwszego kroku.

## Decyzja

- **`derives HttpEndpoints` na traicie.** Makro `HttpEndpoints.derived` najpierw czyta każdą metodę do planu z samych danych (`EndpointPlan`: ścieżka, źródła parametrów, typy), a dopiero potem generuje kod, bo symbole `quotes.reflect` nie przechodzą do zagnieżdżonych splice'ów. Wygenerowany kod woła `EndpointSupport`, więc przy żądaniu nie ma refleksji. Reguły dostępu bierze z `AccessRules.of[T]` (ADR 0073).
- **`@Controller` w `02_annotations`** jako adnotacja runtime, rozpoznawana przez skaner jak `@Component`, bo adnotacje Scali nie są widoczne w runtime. `WebServer` znajduje endpointy kontrolera przez towarzysza jego traitu (pole `MODULE$` i metoda zwracająca `HttpEndpoints`). Brak takiego traitu albo dwa kontrolery tej samej trasy to `WebSetupException` przy starcie.
- **Konwertery błędów**: konwerter wskazany nad metodą musi obsługiwać typ błędu metody (inaczej błąd kompilacji), a konwerter traitu dotyczy tylko metod, których błędy obsługuje. Kolejność: metoda, trait, `HttpError`, `FallbackErrorConverter`, 500.
- **Własne typy żądania i odpowiedzi** (`HttpRequest`, `HttpResponse`, `Status`) dla filtrów; http4s widać tylko w `HttpMiddleware` i w moście `Http4sBridge`. Problem Details jest pisany ręcznie jako JSON, bo `web` nie zależy od biblioteki JSON (przyjdzie z COILIX-00024).
- **Uwierzytelnianie tylko z `Authorization: Bearer`**; nieprawidłowe poświadczenia dają 401 także na publicznym endpoincie, żeby zły token nie przechodził po cichu jako anonim.
- **`@Context`** w tym kroku obsługuje `Principal`, `Option[Principal]`, `AccessContext` i `RequestContext`; `PrincipalMapper[A]` dojdzie w kolejnym kroku. `ParamDecoder` dla `@ValueType` i `@Enumerated` dojdzie z COILIX-00024.
- **`WebTestClient` jest w `web`, nie w testkicie**, bo testkit to moduł rdzenia i nie może zależeć od modułu funkcji.
- **Serwery startują w `onContextStarted`** (`WebServer` jest słuchaczem kontekstu jak `DefaultCluster`), a zamykanie ustawia readiness `web` na `Down`, czeka `drain-delay` i zamyka serwery z `shutdown-timeout`; Ember czeka w tym czasie także na bezczynne połączenia keep-alive.
- **Listy w configu** (`cors.allowed-origins`, `disabled-endpoints`, `access-log.masked-headers`) są tekstem rozdzielanym przecinkami, żeby dało się je ustawić z linii poleceń i w testkicie.

## Konsekwencje

- Testy demo i dokumentacji ustawiają porty 0 albo wyłączają serwery przez właściwości systemowe, bo każdy kontekst z `web` na classpath startuje serwery.
- `web` zależy od rdzenia (`concurrency`, `diagnostics`, `security`) i od http4s; nie zależy od innych modułów funkcji.
