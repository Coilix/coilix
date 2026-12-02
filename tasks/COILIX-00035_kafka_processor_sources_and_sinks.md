# COILIX-00035: Uniwersalne źródła, przepływy i ujścia procesorów Kafki

> Uwaga opiekuna z 2026-11-28: `KafkaProcessor` z kroku 5 części 2 COILIX-00032 (ADR 0060) zakłada na sztywno, że czyta rekordy do zatwierdzania z partycji sharda i kończy się zatwierdzeniem offsetów. Przypadków jest dużo więcej: jak czytane jest źródło, co dzieje się przy mapowaniu i gdzie jest ujście.

## Cel

- Procesor czytający Kafkę składa się z wymiennych części: źródło, przepływ i ujście, a `KafkaProcessor` z ADR 0060 jest jednym gotowym złożeniem, a nie jedyną drogą.
- Zatrzymanie z `stopConsuming` i zatwierdzeniem przed zamknięciem konsumenta działa w każdym złożeniu, które zatwierdza offsety.

## Przypadki

- Źródło: wszystkie partycje przez grupę albo partycje sharda, rekordy zwykłe (bez zatwierdzania) albo do zatwierdzenia, surowe bajty albo zdekodowane, kilka tematów naraz.
- Mapowanie: błąd dekodowania kończy strumień albo rekord idzie do DLQ (z ochroną przed pętlą na samym DLQ) i jego offset jest zatwierdzany, a strumień czyta dalej.
- Ujście: zatwierdzanie offsetów, publikacja do innego tematu (z przekazywaną wartością), zapis bez zatwierdzania.

## Zakres

1. Projekt części (źródło, przepływ, ujście) jako typów Coilix nad fs2-kafka, z `KafkaProcessor` przepisanym na jedno z gotowych złożeń.
2. Warianty źródła: grupa albo partycje sharda, z zatwierdzaniem albo bez, surowe albo zdekodowane, kilka tematów.
3. Strategie błędów dekodowania: zakończenie strumienia (dziś) albo DLQ z zatwierdzeniem.
4. Ujścia: zatwierdzanie, publikacja z przekazaniem offsetu dalej (transakcje do rozważenia), brak.

## Poza zakresem

- Scalanie offsetów starych nazw grup (osobny task, gdy będzie potrzebne).

## Do ustalenia

1. Czy źródło grupowe (`subscribe`) ma sens w procesorze z shardami, czy tylko jako osobny styl bez przydziału partycji.
2. Format DLQ i jego temat: z modułem serializacji (COILIX-00024) czy bajty z nagłówkami.
