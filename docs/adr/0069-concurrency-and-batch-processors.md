# 0069: Współbieżność w shardzie i procesory paczkowe

- Status: proponowana
- Data: 2026-11-30
- Task: COILIX-00026 (krok 7)
- Rozwija: 0048 (`StreamProcessor`), 0067 (obsługa błędów elementów), 0068 (klasy błędów i reguły z configu)

## Kontekst

`StatelessProcessor` z ADR 0067 przetwarza elementy sharda po kolei. Wolne wywołania (HTTP, baza) ograniczają wtedy przepustowość sharda, a zwiększanie liczby shardów zmienia podział i wymaga restartu grupy (ADR 0066). Zapisy do Elasticsearch i baz idą wydajnie paczkami, a odpowiedź bulk mówi, które elementy się nie udały. Szkic COILIX-00026 przewidywał `Concurrency` z potwierdzeniami w kolejności źródła (kryterium 13) i `BatchProcessor` z `BatchResult` (kryterium 12).

## Decyzja

- **`ElementProcessor[A]`** to wspólny rodzic `StatelessProcessor` i `BatchProcessor`: `source`, `elementId`, `failures` i `problems` (walidacja ustawień z kodu przy starcie, błąd `ProcessingSetupError.InvalidDefinition`). Assembler wylicza obsługę błędów z configu (ADR 0068) dla każdego `ElementProcessor`.
- **`Concurrency[-A]`** w `StatelessProcessor.concurrency`: `sequential` (domyślnie), `parallel(n)` i `perKey(n)(key)`. Przetwarzanie idzie przez `parEvalMap`, który oddaje wyniki w kolejności wejścia, a potwierdzenia wychodzą po nim sekwencyjnie, więc są w kolejności źródła w całym shardzie (mocniej niż per slot ze szkicu, bez znacznika najwyższego ciągłego potwierdzenia). `perKey` zapisuje przy przyjęciu elementu `Deferred` ostatniego elementu tego klucza i czeka na nie przed pracą; poprzednik jest zawsze wcześniej w strumieniu, więc `parEvalMap` uruchomił go wcześniej i nie ma zakleszczenia.
- **`BatchProcessor[A]`**: `batching` (`Batching(maxSize, maxWait)` przez `groupWithin`, domyślnie 500 elementów albo 1 s), `process(batch, BatchContext): IO[BatchResult[A]]` i `acknowledge(batch, BatchContext)`. Elementy z `BatchResult.failures` (dopasowane po `elementId`) przechodzą przez `FailureHandling` pojedynczo, a ponowienie woła `process` z samym tym elementem. Błąd całego `process` oznacza błąd każdego elementu paczki. Paczka jest potwierdzana w całości po obsłużeniu nieudanych elementów; błąd potwierdzenia ma etap `Acknowledge`. Paczki idą po kolei.
- **`ElementRecovery`** (wewnętrzny) zawiera decyzje z ADR 0067 wydzielone ze `StatelessRun`, więc oba style obsługują błędy tak samo.
- **Statystyki**: `BatchProcessor` liczy jako przetworzone udane elementy paczki i elementy, które udały się przy ponowieniu, a czas mierzy na paczkę.

## Konsekwencje

- Shard wykonuje wolne wywołania równolegle bez zmiany liczby shardów, a commit offsetów zostaje poprawny.
- Przy `parallel` i `perKey` element, który skończył wcześniej, czeka z potwierdzeniem na poprzednie, a `Pause` jednego elementu po chwili wstrzymuje cały shard (wszystkie miejsca `parEvalMap` czekają albo potwierdzenia stoją).
- `Restart` albo `Stop` jednego elementu przy współbieżności anuluje pozostałe elementy w toku; żaden z nich nie jest potwierdzony, więc wracają po restarcie.
- Współbieżność `BatchProcessor` (kilka paczek naraz) i równoległość w `StreamProcessor` zostają poza zakresem: w `StreamProcessor` przepływ sam używa `parEvalMap`.
