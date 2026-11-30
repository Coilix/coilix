# 0064: Wywołania między replikami

- Status: proponowana
- Data: 2026-11-30
- Task: COILIX-00027 (krok 2, część 1)
- Rozwija: 0021 (tożsamość repliki), 0042 i 0043 (`IO`, `Resource`), 0059 (tematy Kafki z kodekami)

## Kontekst

Moduł `cluster` zna tożsamość repliki, ale repliki nie rozmawiają ze sobą. Szkic COILIX-00027 opisuje `Cluster`, `ClusterClient`, endpointy, handlery, kodeki i transport, jeszcze w stylu blokującym (`Either` zamiast efektu, handler zwracający wartość, wątki wirtualne). Od ADR 0042 i 0043 kontrakty wołane przez runtime w kodzie aplikacji zwracają `IO`. Krok 2 jest duży, więc dzielimy go: najpierw API wywołań z transportem w pamięci, potem wykrywanie awarii (heartbeat, stany członków, epoka, zdarzenia członkostwa).

## Decyzja

- **`ClusterEndpoint[Req, Res](name)`** niesie kodeki żądania i odpowiedzi w drugiej liście parametrów (`using`), tak jak `KafkaTopic` niesie kodeki kluczy i wartości. Wywołanie nie potrzebuje więc kodeków w sygnaturze: `cluster.client.ask(member, endpoint, request)`.
- **`ClusterHandler[Req, Res]`** to bean z `endpoint` i `handle(request, from): IO[Res]`. `DefaultCluster` zbiera handlery z utworzonych beanów w `onContextStarted`, jak szyna zdarzeń zbiera odbiorców, więc handler może sam wstrzykiwać `Cluster` bez cyklu zależności. Dwa handlery jednego endpointu to błąd startu (`DuplicateClusterHandlerException`).
- **`ClusterClient`** na `IO`: `ask` (`EitherT[IO, ClusterError, Res]`), `broadcast` (`IO[Map[Member, Either[ClusterError, Res]]]`, wszyscy członkowie naraz, łącznie z tą repliką), `tell` (bez czekania, na `Supervisor` klastra, błąd do logu) i `askCoordinator`. Wywołanie bez limitu czeka `coilix.cluster.request-timeout` (5 s). Wywołanie tej repliki idzie do handlera bez transportu, ale przez kodeki, więc zachowuje się tak samo jak zdalne.
- **`ClusterError`** (enum) to wartości, a nie wyjątki: `Unreachable`, `Timeout`, `NoHandler`, `HandlerFailed`, `InvalidMessage`. `Rejected` (stara epoka) i `Unauthorized` (podpisy) dojdą razem z epoką i transportem HTTP.
- **`ClusterCodec[A]`** (zastąpiony przez `ProtoCodec`, ADR 0065) pisze do `DataOutput` i czyta z `DataInput`, bez nazw typów i pól. Ma instancje dla typów prostych, `UUID`, `Instant`, `FiniteDuration`, `Option`, `List` i `Map`, `imap` oraz `derives` dla case class i enumów przez `Mirror` (pola po kolei, przypadek przez ordinal). Most do kodeków COILIX-00024 przyjdzie w module integracyjnym.
- **`ClusterTransport`** (SPI): `members`, `send(target, request): IO[ClusterReply]` i `serve(self, receiver): ResourceIO[Unit]`. Bean `clusterTransport` ma `@ConditionalOnMissingBean`, więc `cluster-http` podmieni go swoim. `coilix.cluster.transport` wybiera `none` (domyślnie: tylko ta replika, inne są nieosiągalne) albo `in-memory` (`InMemoryClusterNetwork`, wspólny bean kilku kontekstów w jednej JVM, bez globalnego stanu).
- **`Cluster`**: `self`, `members` (członkowie, do których sięga transport, zawsze z tą repliką, po numerze) i `coordinator` (najniższy numer). Replika zaczyna obsługiwać żądania po starcie kontekstu i przestaje na początku zamykania, więc do tego czasu i od tej chwili pozostali widzą ją jako nieosiągalną.

## Konsekwencje

- Moduły frameworka i aplikacje mogą wywoływać inne repliki. Procesory tła dostaną na tym operacje w całym klastrze (COILIX-00026 krok 10).
- Do czasu heartbeatu członkowie to repliki, które transport aktualnie osiąga, wszystkie bez stanu (`Up`). Wykrywanie awarii, stany `Suspect`/`Down`/`Leaving`, epoka koordynatora i `MembershipListener` przychodzą w drugiej części kroku 2.
- Kolejność wywołań jednego endpointu do jednej repliki nie jest gwarantowana. Szkic wymagał jej, ale żaden moduł jej jeszcze nie potrzebuje.
- Do transportu sieciowego (`cluster-http`) klaster kilku podów działa z `none`.
