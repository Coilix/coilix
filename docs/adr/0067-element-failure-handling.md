# 0067: Obsługa błędów pojedynczych elementów procesorów

- Status: proponowana
- Data: 2026-11-30
- Task: COILIX-00026 (krok 6, część 1)
- Rozwija: 0037 (procesory, nadzór), 0044 (procesory na `IO`), 0048 (`StreamProcessor`), 0063 (statystyki shardów)

## Kontekst

Do tej pory każdy błąd pracy sharda restartował cały shard według `RestartPolicy`. Jeden zły element blokował więc partycję: po restarcie wracał, znowu psuł pracę, a po `max-attempts` shard przechodził w `Failed` (to samo zachowanie ma `flow` w bulldozerze, który nie ma ponowienia elementu, pominięcia, dead letter ani wykrywania trującego elementu). Szkic z COILIX-00026 zakładał `StatelessProcessor` z `InputSource`, ale źródła przeszły na `fs2.Stream` (ADR 0048), a w `StreamProcessor` przepływ jest własnym `Pipe` aplikacji, w który Coilix nie wchodzi elementami.

## Decyzja

- **`StatelessProcessor[A]`** to nowy styl procesora: `source(shard): Stream[IO, A]`, `process(element, context): IO[Unit]`, `acknowledge(element, context): IO[Unit]` (domyślnie nic), `elementId(element): String` (domyślnie `toString`) i `failures: FailureHandling`. Coilix przetwarza elementy po kolei przez to samo złożenie źródła i przepływu co `StreamProcessor` (`ShardStream`), więc zatrzymanie kończy czytanie, a przeczytane elementy są jeszcze przetwarzane. Uruchamia go `FiberEngine`.
- **Etapy** błędu elementu: `Process` i `Acknowledge` (nowy przypadek `FailureStage`); `Prepare` dalej idzie tylko przez politykę restartu. Etapy `State`, `Emit` i `Tick` przyjdą z procesorami stanowymi i wyjściami.
- **Decyzje** (`FailureDecision`): `Retry(backoff, attempts, exhausted)` budowane przez `retry(backoff).upTo(n).thenX`, `Pause(duration)`, `Skip`, `DeadLetter`, `Restart`, `Stop`. `Retry` i `Pause` czekają w workerze (źródło nic nowego nie oddaje), a zatrzymanie sharda przerywa czekanie bez potwierdzenia elementu. `Restart` i `Stop` kończą pracę wyjątkiem wewnętrznym `ElementFailedException`, z którego worker zgłasza pierwotny błąd z etapem; `Stop` to nowe zdarzenie `WorkerEvent.Halted`, które w `ShardSupervision` prowadzi od razu do `Failed` bez restartu.
- **`FailureHandling`**: reguły po kolei (`on[E]` po typie wyjątku albo przyczyny w łańcuchu, `at(stage)`, `when(opis)(predykat)`), `poisonAfter(n)(decyzja)` sprawdzane przed regułami i `otherwise`. Builder startuje od `FailureHandling.default`, czyli `Restart` i `poisonAfter(5)(Stop)`.
- **Spójność**: element może przepaść (`Skip`, `DeadLetter`, także jako `then` po `Retry`) tylko na etapie `Process`. Reguła bez etapu, która gubi element, jest pomijana na innych etapach, a `otherwise` zamienia się tam na `Restart`. Reguła z jawnym etapem, który nie pozwala na utratę, reguła dla `Prepare`, `upTo` mniejsze od 1, pauza niedodatnia i `poisonAfter` mniejsze od 1 to błąd startu `ProcessingSetupError.InvalidFailureHandling`.
- **Licznik dostarczeń** (`DeliveryCounts`) jest w `Shard` obok `metrics`, więc przeżywa restarty workera. Element jest liczony po `elementId` przy przyjściu i zapominany po potwierdzeniu, więc pamięta się tylko elementy, które wróciły po restarcie. `ElementContext` niesie numer dostarczenia i próby.
- **Dead letter**: jeden bean `DeadLetterQueue` dla wszystkich procesorów (`publish(DeadLetterEntry[Any])`), domyślnie `InMemoryDeadLetterQueue` z `@ConditionalOnMissingBean`, który loguje wpis i trzyma ostatnie `coilix.processors.dead-letter-capacity` (1000) wpisów, z odczytem przez `DeadLetterBrowser` (`list`, `discard`). Nieudana publikacja to `Restart`, więc element nie ginie. Wpis ma procesor, shard, `elementId`, wartość, `FailureInfo` z etapem, liczbę prób i dostarczeń.
- **Statystyki**: `ShardCounters` dostaje `retried`, `paused`, `skipped` i `deadLettered`.

## Konsekwencje

- Jeden zły element nie blokuje sharda: trafia do dead letter, zostaje pominięty albo zatrzymuje tylko swój shard, a przejściowe błędy są ponawiane bez restartu i ponownego `prepare`.
- `Shard` ma nowy parametr `deliveries`, a `WorkerEvents` metodę `halted`, więc własne silniki i ręcznie tworzone shardy trzeba dopasować (moduł jest przed pierwszym wydaniem).
- `StreamProcessor` i `IOProcessor` dalej nie mają obsługi błędów elementów; ich błąd to restart sharda.
- Druga część kroku 6: `ErrorClassifier` (klasy błędów `Transient`/`Permanent` dla całej aplikacji), reguły z configu nadpisujące kod i `replay` dead letter na właściwej replice (z krokiem 10).
