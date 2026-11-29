# COILIX-00035: Uniwersalne źródła, przepływy i ujścia procesorów Kafki

> Uwaga opiekuna z 2026-11-28: `KafkaProcessor` z kroku 5 części 2 COILIX-00032 (ADR 0060) zakłada na sztywno, że czyta rekordy do zatwierdzania z partycji sharda i kończy się zatwierdzeniem offsetów. Przypadków jest dużo więcej: jak czytane jest źródło, co dzieje się przy mapowaniu i gdzie jest ujście. `TopicSubscriber` bulldozera daje wiele takich uchwytów.

## Cel

- Procesor czytający Kafkę składa się z wymiennych części: źródło, przepływ i ujście, a `KafkaProcessor` z ADR 0060 jest jednym gotowym złożeniem, a nie jedyną drogą.
- Zatrzymanie z `stopConsuming` i zatwierdzeniem przed zamknięciem konsumenta działa w każdym złożeniu, które zatwierdza offsety.

## Przypadki z bulldozera (`TopicSubscriber`)

- Źródło: wszystkie partycje przez grupę (`allPartitions*`) albo partycje sharda (`selectedPartitions*`), rekordy zwykłe (`Plain`, bez zatwierdzania) albo do zatwierdzenia (`Committable`), surowe bajty (`*Raw`) albo zdekodowane, kilka tematów naraz (`allPartitionsCommittableSafeAll`).
- Mapowanie: błąd dekodowania kończy strumień albo, w wariantach `Safe`, rekord idzie do DLQ (z ochroną przed pętlą na samym DLQ) i jego offset jest zatwierdzany, a strumień czyta dalej.
- Ujście: zatwierdzanie offsetów, publikacja do innego tematu (`producerFlow`, `flexiFlow` z przekazywaną wartością), zapis bez zatwierdzania.

## Zakres

1. Projekt części (źródło, przepływ, ujście) jako typów Coilix nad fs2-kafka, z `KafkaProcessor` przepisanym na jedno z gotowych złożeń.
2. Warianty źródła: grupa albo partycje sharda, z zatwierdzaniem albo bez, surowe albo zdekodowane, kilka tematów.
3. Strategie błędów dekodowania: zakończenie strumienia (dziś) albo DLQ z zatwierdzeniem.
4. Ujścia: zatwierdzanie, publikacja z przekazaniem offsetu dalej (transakcje do rozważenia), brak.

## Poza zakresem

- Obsługa starych nazw grup (legacy group names) z bulldozera przychodzi przy przepisywaniu bulldozera na Coilix, razem z innymi usprawnieniami z tej migracji.

## Do ustalenia

1. Czy źródło grupowe (`subscribe`) ma sens w procesorze z shardami, czy tylko jako osobny styl bez przydziału partycji.
2. Format DLQ i jego temat: z modułem serializacji (COILIX-00024) czy bajty z nagłówkami.
