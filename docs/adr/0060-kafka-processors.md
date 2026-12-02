# 0060: Procesory czytające Kafkę, partycje jako sloty

- Status: proponowana
- Data: 2026-11-28
- Task: COILIX-00032 (krok 5, część 2)
- Rozwija: 0043 (Kafka na fs2-kafka), 0048 (procesory strumieniowe z opróżnianiem), 0059 (moduł Kafki)

## Kontekst

Przepływy czytające Kafkę shardami liczą partycje sharda i przypisują je konsumentowi ręcznie, zapisują paczki i zatwierdzają offsety, a przy zatrzymaniu opróżniają przepływ. W Coilix shardy i ich przydział do replik ma moduł `processing`, a klienta moduł `kafka`. Moduły funkcji nie zależą od siebie, więc połączenie idzie do modułu integracyjnego (ADR 0043).

`StreamProcessor` (ADR 0048) przerywa źródło sygnałem zatrzymania. Dla Kafki to za mało: zakończenie strumienia rekordów zamyka konsumenta, a wraz z nim zatwierdzanie, więc offsety ostatniej paczki by przepadły i rekordy przyszłyby drugi raz.

## Decyzja

- **Moduł `30_processing_kafka` (`coilix-processing-kafka`, grupa wydań `kafka`)** zależy od `processing` i `kafka`. Nie ma beanów ani `CoilixModule`, tylko styl procesora.
- **`KafkaProcessor[K, V]`** rozszerza `IOProcessor` z finalnym `run`, więc uruchamia go `FiberEngine` bez nowego silnika. Procesor podaje `clients: KafkaClients` (zwykle z konstruktora), `topic` i `flow: Pipe[IO, CommittableConsumerRecord[IO, K, V], CommittableOffset[IO]]`, który emituje offsety przetworzonych rekordów. Coilix zatwierdza je przez `KafkaClient.commits` klienta tematu. Grupa to domyślnie nazwa procesora.
- **Partycje są slotami.** Partycja `p` należy do sharda `p % shards`, tak jak slot w `SlotSet`. Shard czyta swoje partycje przez `assign`, bez równoważenia grupy, więc partycje przechodzą między replikami razem z shardami według `ShardAssignment`, a grupa tylko przechowuje offsety. Modulo zamiast ciągłych zakresów, żeby partycje zachowywały się jak każdy inny slot.
- **Liczba slotów.** `ProcessorDefinition` dostaje `defaultSlots` (domyślnie 256, jak dotąd), a `KafkaProcessor` podaje liczbę partycji z `TopicSettings` tematu. Klucz `slots` w configu nadal ma pierwszeństwo. Shard przy starcie pyta konsumenta o partycje tematu i czyta wszystkie swoje, także gdy ich liczba różni się od liczby slotów; wtedy loguje ostrzeżenie. Żadna partycja nie zostaje bez sharda.
- **Zatrzymanie przez `stopConsuming`.** Sygnał zatrzymania sharda woła `stopConsuming` konsumenta: fs2-kafka przestaje pobierać, rekordy już pobrane przechodzą przez przepływ, `commits` zatwierdza ostatnią paczkę, a konsument zamyka się dopiero po zakończeniu całego strumienia. Limit daje `drain-timeout` procesora, jak w `StreamProcessor`.
- **Shard bez partycji** (więcej shardów niż partycji, albo brak tematu) czeka na zatrzymanie i loguje ostrzeżenie, zamiast kończyć pracę, bo zakończenie uruchomiłoby `on-completion`.

## Konsekwencje

- Przepływ ładujący zdarzenia paczkami zapisuje się jako `KafkaProcessor` z `groupWithin(50, 5.seconds)`, zapisem paczki i emisją jej offsetów (przykład `OrderArchiving` w przewodniku Kafki).
- Liczba shardów procesora Kafki nie może przekroczyć liczby slotów, czyli partycji z `TopicSettings`, chyba że config ustawi więcej slotów.
- Partycje dodane do tematu w trakcie działania shard zobaczy po restarcie.
- Odzyskiwanie offsetów usuniętych przez retencję jest w module Kafki dla każdej drogi czytania, także dla shardów (ADR 0061).
