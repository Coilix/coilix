# COILIX-00029: Integracja z Pekko Streams

> **Zastąpiony** 2026-11-25 przez COILIX-00032 i ADR 0043: Coilix rezygnuje z Pekko na rzecz fs2.

## Cel (pierwotny)

- `ActorSystem` i `Materializer` jako beany z cyklem życia, jedne na aplikację.
- Procesor tła (COILIX-00026) jako graf Pekko uruchamiany per shard, sterowany przez wartość materializowaną, nadzorowany i restartowany jak inne procesory.
- Mosty `IO` ↔ Pekko (`mapIO`, `Source.io`, `Sink.foreachIO`) z `IORuntime` z beana.
- Źródła i ujścia Pekko w konektorach (Kafka, Elasticsearch, SFTP).

## Wynik

Moduł `pekko` powstał (ADR 0036), a potem został usunięty: przegląd przepływów pokazał, że wszystkie są liniowe i dają się zapisać na fs2 (ADR 0043). Procesory stoją na `IO` i fs2 (ADR 0044, 0048), a Kafka na fs2-kafka (ADR 0059, 0060).
