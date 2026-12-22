# COILIX-00060: Klucze identyfikatorów i routing po kubełku

## Cel

Identyfikatory, które należą do siebie, trafiają do tej samej partycji Kafki i tego samego sharda procesora, a typ deterministyczny może mieć kilka kluczy.

## Zakres

- Rodzaj identyfikatora w obiekcie towarzyszącym: `TimeOrderedIdType` i `DeterministicIdType`, `EntityType.idKind` z niego.
- Klucze `Key` w `DeterministicIdType`, kilka na typ, `ofKey` i `deterministic`.
- Routing: `Key.routedBy`, `Bucket.of(id)`, `newIdRoutedBy(id)`.
- `IdPartitioner` w producentach `29_kafka`, `ShardKeys.slotOf(id)` i `slotOfKey` w `27_processing`.
- Demo (zamówienia i usterki w kubełku rekordu pojazdu), przykład i przewodnik `entities` EN/PL, changelogi, ADR 0103.

## Kryteria akceptacji

1. Klucz innego typu w `ofKey` i `newId` na typie deterministycznym się nie kompilują.
2. Dwa klucze o tych samych polach, ale różnych klasach, dają różne identyfikatory.
3. `newIdRoutedBy` i `routedBy` dają kubełek wskazanego identyfikatora.
4. Rekordy z identyfikatorami jednego kubełka trafiają na partycję `kubełek % partycje`, a inne klucze tam, gdzie umieściłby je klient Kafki.
5. Slot identyfikatora to `kubełek % sloty`.

## Poza zakresem

- `_routing` w Elasticsearchu.
