# 0063: Statystyki shardów i zdarzenia procesorów

- Status: proponowana
- Data: 2026-11-30
- Task: COILIX-00026 (krok 5, część statystyk i zdarzeń; część kroku 10)
- Rozwija: 0037 (procesory tła), 0044 (procesory na `IO`), 0048 (procesory strumieniowe), 0055 (szyna zdarzeń na `IO`), 0060 (procesory Kafki)

## Kontekst

`ProcessorManager.status` pokazuje stan sharda, restarty i ostatni błąd, ale nie mówi, ile shard przerobił. Bulldozer miał `ShardMetrics`: liczniki Kamona per flow i shard (błędy, zakończenia, restarty, czas przetwarzania, elementy w toku, czasy ostatniego błędu i zakończenia) mieszane do kontekstu sharda. Coilix nie ma jeszcze modułu metryk (`processing-micrometer` jest w kroku 13), a stan sharda zmienia się tylko w managerze, więc nikt poza nim nie dowie się o przejściach i awariach.

## Decyzja

- **`ShardMetrics` w `Shard.metrics`**: liczniki w `Ref`, jeden na shard repliki, tworzone przy przydziale i przekazywane każdemu startowi workera (`Shard.renewed` daje nowy sygnał stopu z tymi samymi licznikami). Restart nie zeruje liczników.
- **`ShardCounters`**: `received`, `processed`, `lastProcessed` i `ProcessingTime` (liczba, suma, maksimum i średnia mierzonych kroków). Percentyle, tempo i lag per slot przyjdą razem z modułem metryk i kolejnymi konektorami, bo wymagają histogramów i okien czasowych, a nie zwykłego licznika.
- **Kto liczy**:
  - `StreamProcessor` liczy jako `received` każdy chunk przekazany przepływowi. `processed` raportuje przepływ, bo jego wyjście nie musi odpowiadać wejściu (paczki).
  - `KafkaProcessor` liczy pobrane rekordy jako `received`, a offsety wyemitowane przez przepływ jako `processed`, bo jeden offset to jeden przetworzony rekord.
  - `IOProcessor` raportuje sam przez `recordProcessed` albo `timed(work, count)`, który liczy elementy i czas kroku tylko przy sukcesie.
- **`ShardStatus.counters`**: liczniki są w wyniku `status`, więc nie trzeba nowej operacji managera ani drugiej drogi do stanu sharda.
- **`ProcessorEvent`** (enum): `ShardStateChanged(processor, shard, from, to, at)` przy każdej zmianie stanu workera i `ShardFailed(processor, shard, failure)` przy każdej awarii. Zdarzenia idą przez `EventPublisher` modułu `events`, więc odbiorcy to zwykłe `@EventListener` i `ApplicationEventListener`, bez osobnego `ProcessorListener` ze szkicu taska. `processing` zależy od `events` (moduł rdzenia), a manager dostaje `Option[EventPublisher]`, więc bez szyny zdarzenia przepadają.
- **Kolejka zdarzeń**: manager wkłada zdarzenia do kolejki, z której publikuje je osobny fiber, po kolei. Odbiorca synchroniczny nie biegnie więc w pętli sterującej managera i jej nie hamuje. Przy zamykaniu kolejka publikuje zaległe zdarzenia, najwyżej przez kilka sekund.
- **Zdarzenia elementów** (`ElementFailed`, `ElementRetried`, `ElementSkipped`, `ElementDeadLettered`) przyjdą z obsługą błędów w kroku 6, a `ShardAcquired`, `ShardReleased`, `Resharded`, `Paused`, `Resumed` z krokami 9 i 10, gdy pojawią się te operacje.

| Bulldozer (`ShardMetrics` na Kamonie) | Coilix |
|---|---|
| `processingTimeMs` | `ProcessingTime` z `timed` |
| `completionsTotal`, `lastCompletionEpochMs` | `processed`, `lastProcessed` |
| `errorsTotal`, `lastErrorEpochMs`, `restartsSoFar` | `ShardStatus.restarts` i `lastFailure`, zdarzenie `ShardFailed` |
| `restartsPlannedTotal`, `restartsGiveUpTotal` | `ShardStateChanged` do `Backoff` i do `Failed` |
| etykiety `flow`, `flowType`, `shard` | `processor` i `shard` w zdarzeniach i statusie |

## Konsekwencje

- Moduł metryk (np. Micrometer) zbuduje widok z `status` i `ProcessorEvent` bez zmian w procesorach.
- Aplikacja reaguje na awarie shardów zwykłym odbiorcą zdarzeń, np. alertem.
- Testy, które spisują wszystkie zdarzenia aplikacji, widzą teraz też `ProcessorEvent`.
