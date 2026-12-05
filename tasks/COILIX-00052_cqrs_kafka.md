# COILIX-00052: Komendy CQRS przez Kafkę (`cqrs-kafka`)

## Cel

Komendy taśmy CQRS (COILIX-00051) przychodzą z tematu Kafki i wychodzą na niego, np. komendy następcze dla innej taśmy albo innego serwisu. Aplikacja bez Kafki dalej ma taśmę i wykonuje komendy następcze w procesie.

## Zakres

1. Moduł integracyjny `37_cqrs_kafka` (`cqrs` + `kafka` + `processing-kafka`).
2. Konsument komend jako procesor `processing-kafka`: dekoduje komendę i `CommandOrigin` przez `CommandCodec`, woła `CommandBus.send` z polityką ponowień wejścia Kafki (więcej prób niż domyślna), błędy przewidziane i nieprzewidziane według `FailureHandling` procesora (dead letter).
3. Wysyłka komendy na temat dla efektów aplikacji (`KafkaCommandSender`), z kluczem partycji z klucza komendy, żeby komendy jednego stanu szły po kolei.
4. Tematy komend z configu, np. `coilix.cqrs.kafka.topics.<taśma>`.
5. Demo i przewodnik w obu językach, changelog.

## Poza zakresem

- Format kodeka (ustalany w COILIX-00051).
- Opóźnione wykonanie: COILIX-00053.
