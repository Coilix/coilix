# 0071: Wstrzymanie shardów i zdrowie procesorów

- Status: proponowana
- Data: 2026-12-01
- Task: COILIX-00026 (krok 9)
- Rozwija: 0037 (nadzór shardów), 0040 (zdrowie aplikacji), 0066 (grupy bez reshardingu)

## Kontekst

`ProcessorManager` umiał startować, zatrzymywać i restartować shardy. Zatrzymanie oddaje shard i zamyka źródło, a restart gubi stan workera. Przy przeglądzie albo awarii systemu docelowego operator chce na chwilę wstrzymać pobieranie bez oddawania sharda i bez utraty stanu w pamięci, np. stanów `StatefulProcessor`. Szkic COILIX-00026 przewidywał `pause`/`resume` i `ProcessingHealth` (`Up`, `Degraded`, `Down`); `reshard` i przekazanie sharda odpadły z ADR 0066.

## Decyzja

- **Stan `WorkerState.Paused`** i zdarzenia `PauseRequested`/`ResumeRequested` w `ShardSupervision`: `Running` → `Paused` z poleceniem `PauseWorker`, `Paused` → `Running` z `ResumeWorker`. Wstrzymanie sharda w innym stanie i wznowienie niewstrzymanego to brak zmian (idempotencja jak przy `stop`). Wstrzymany shard zatrzymuje się, restartuje, kończy i pada tak jak działający.
- **Sygnał w `Shard`**: `pauseSignal: SignallingRef[IO, Boolean]` przeżywa restarty workera jak liczniki; manager ustawia go poleceniami i zeruje przy każdym starcie workera, więc restart wstrzymanego sharda uruchamia go bez wstrzymania. `shard.paused` i `shard.awaitResumed` są dla `IOProcessor`, który nie ma źródła.
- **Wstrzymanie czytania, nie przetwarzania**: `ShardStream` (style strumieniowe i elementowe) i `PartitionReader` Kafki czytają przez `pauseWhen`, więc elementy już przeczytane przechodzą dalej, a fs2-kafka przestaje pobierać rekordy wstrzymanego strumienia. Sygnał zatrzymania działa także we wstrzymanym shardzie.
- **API**: `pause`/`resume` procesora i sharda w `ProcessorManager` z `ProcessorError` jak pozostałe operacje (`ShardNotOwned` dla cudzego sharda).
- **`ProcessingHealth`** (`status: HealthStatus`, `reasons`): `Down` przy shardzie `Failed`, `Degraded` przy `Backoff` albo `Paused`, z powodem per shard. `processing` zależy od rdzeniowego `diagnostics` i rejestruje `ProcessingHealthIndicator` (`processing`, `Readiness`), bo nieudany shard nie czyni poda martwym.

## Konsekwencje

- Wstrzymanie zostawia shard przypisany i stan w pamięci, a gotowość repliki spada do `Degraded`, więc load balancer i alerty to widzą.
- Lag ponad próg i rozjazd configu między replikami (szkic) nie wchodzą do zdrowia: lag przyjdzie z metrykami konektorów, a rozjazd configu odpadł z ADR 0066.
- Wstrzymanie i wznowienie w całej grupie podów należy do kroku 10 (sterowanie przez `ClusterClient`).
