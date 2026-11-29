# 0061: Offsety usunięte przez retencję w module Kafki

- Status: proponowana
- Data: 2026-11-29
- Task: COILIX-00032 (krok 5, część 3)
- Rozwija: 0059 (moduł Kafki), 0060 (procesory czytające Kafkę)

## Kontekst

Grupa konsumentów, która nie czytała partycji dłużej niż retencja tematu, ma zatwierdzony offset przed najstarszym rekordem zachowanym na brokerze. Kafka idzie wtedy za `auto.offset.reset`: przy `latest` przeskakuje na koniec i pomija rekordy, które jeszcze są, a przy `none` konsument pada. Bulldozer naprawiał to w `KafkaRecoveryService.recoverOffsets`, wołanym ręcznie na początku każdego flow, z poprawką retencji, scalaniem offsetów starych nazw grup i odczytem offsetów źródła z nagłówków tematu docelowego.

W Coilix Kafkę czytają różne drogi: `subscribe` (grupa z równoważeniem), `assign` (wybrane partycje), własny czytnik na `consumer` i shardy `KafkaProcessor`. Poprawka nie może być prywatną sprawą jednej z nich ani krokiem, o którym aplikacja musi pamiętać.

## Decyzja

- **Ustawienie klienta `consumer.removed-offsets`** (enum `RemovedOffsets`): `oldest` (domyślnie) przesuwa usunięty offset na najstarszy zachowany rekord, zanim grupa zacznie czytać, a `reset` zostawia go `offset-reset`. Ustawienie jest per klient, obok `offset-reset`, bo oba mówią, gdzie grupa zaczyna.
- **`KafkaAdmin.removedOffsets` i `moveRemovedOffsets`**: ogólne operacje administracyjne. Porównują zatwierdzone offsety grupy z najstarszymi w partycjach i przesuwają tylko te usunięte. Partycje bez zatwierdzonego offsetu zostają przy `offset-reset`.
- **`KafkaClient.prepareOffsets(topic, group[, partitions])`** stosuje ustawienie klienta. `subscribe` woła je dla wszystkich partycji tematu przed dołączeniem do grupy, `assign` dla swoich partycji, a shard `KafkaProcessor` dla partycji sharda przed `assign`. Własny czytnik na `consumer` woła je sam.
- **Najlepsza próba.** Zmiana offsetów wymaga grupy bez aktywnych członków. Gdy się nie uda (np. inna replika już czyta temat przez `subscribe`), offsety zostają, a log dostaje ostrzeżenie. Grupy na `assign` nie mają członków, więc shardy na różnych replikach przesuwają offsety swoich partycji bez kolizji.
- **Ostrzeżenie w logu** wymienia partycje, w których retencja usunęła offsety, bo to oznacza utracone rekordy.

| Bulldozer | Coilix |
|---|---|
| `recoverOffsets(topic, group)` wołane w każdym flow | `prepareOffsets` wołane przez `subscribe`, `assign` i shardy procesorów |
| zawsze włączone | `consumer.removed-offsets: oldest \| reset` per klient |
| `retentionDrift` | `KafkaAdmin.removedOffsets` |
| `bestEffort` | ostrzeżenie w logu i czytanie dalej |

## Konsekwencje

- Aplikacja nie musi pamiętać o odzyskiwaniu: każda droga czytania w Coilix traci po długiej przerwie tylko rekordy usunięte przez retencję, także przy `offset-reset: latest`.
- Przy `subscribe` w trakcie wdrożenia kroczącego nowa replika może trafić na aktywną grupę i pominąć poprawkę. Poprawka zadziała przy pierwszym starcie, kiedy nikt nie czyta, czyli po przerwie dłuższej niż retencja, o którą tu chodzi.
- Scalanie offsetów starych nazw grup (`legacyGroupIds`) przyjdzie z migracją bulldozera (COILIX-00035). `recoverFromTarget` (offsety źródła z nagłówków tematu docelowego) pomijamy, bo żaden flow bulldozera go nie używa. Jeśli wróci, będzie osobną wartością `removed-offsets` albo operacją `KafkaAdmin`, a nie kodem jednego procesora.
