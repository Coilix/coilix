# 0103: Klucze identyfikatorów i routing po kubełku

- Status: proponowana
- Data: 2026-12-18
- Task: COILIX-00060
- Rozwija: 0102 (encje i Elasticsearch)

## Kontekst

Identyfikator z ADR 0102 niesie kubełek, ale rodzaj identyfikatora deklarował typ encji, a kubełek dało się podać tylko jako liczbę. Obiekty, które należą do siebie, jak zamówienie i jego właściciel, nie miały prostego sposobu, żeby trafić do tej samej partycji Kafki i tego samego sharda procesora. Typ deterministyczny z jednym typem klucza nie pozwalał też tworzyć identyfikatorów jednego typu z różnych zestawów danych, np. kategorii głównej z nazwy, a podkategorii z nazwy i rodzica.

## Decyzja

- **Rodzaj identyfikatora należy do obiektu towarzyszącego.** `TimeOrderedIdType` daje tylko `newId`, `newIdIn(bucket)` i `newIdRoutedBy(id)`, a `DeterministicIdType` tylko `ofKey` i `deterministic`. `EntityType.idKind` jest brany z obiektu towarzyszącego, więc encja go nie deklaruje.
- **Kilka kluczy na typ.** Klucze to case classy rozszerzające `Key` z obiektu towarzyszącego (`derives CanonicalKey`). `ofKey` przyjmuje tylko klucze swojego typu, a nazwa klasy klucza jest częścią hasha, więc dwa klucze o tych samych polach dają różne identyfikatory.
- **Routing wybiera klucz albo wywołanie.** Domyślnie identyfikator deterministyczny ma kubełek z hasha klucza, a czasowy losowy. `Key.routedBy` daje kubełek innego identyfikatora (`Bucket.of(id)`, dowolnego typu) albo dowolnej wartości (`Bucket.ofKey(value)`), a `newIdRoutedBy(id)` tworzy identyfikator czasowy w kubełku innego. Nie ma sztywnej relacji rodzica w typie.
- **Kafka:** każdy producent klienta ma `IdPartitioner`. Klucz, który jest tekstem identyfikatora Coilix, idzie do partycji `kubełek % partycje`. Inne klucze idą tam, gdzie umieściłby je klient Kafki (murmur2), a rekordy bez klucza do losowej partycji. Tematy niczego nie deklarują, a `partitioner.class` w ustawieniach producenta zastępuje ten partycjoner.
- **Procesory:** `ShardKeys.slotOf(id)` to `kubełek % sloty`, a magazyn stanu w pamięci kładzie klucze-identyfikatory do slotu ich kubełka. Gdy sloty są partycjami tematu, stan klucza leży w slocie jego partycji.
- **Elasticsearch nie używa `_routing`.** Dokumenty dalej rozkładają się po shardach indeksu domyślnie.

## Konsekwencje

- Rekordy z kluczem-identyfikatorem trafiają do innych partycji niż przy domyślnym partycjonerze. Moduły Kafki nie są jeszcze wydane, więc nie wymaga to migracji.
- Tematy z tą samą liczbą partycji kładą identyfikatory z jednego kubełka na tę samą partycję. Przy różnej liczbie partycji wspólny kubełek nadal daje stały, ale inny numer partycji.
- Klucz z tekstem identyfikatora innej aplikacji Coilix też jest rozpoznawany, bo kubełek jest częścią tekstu.
- Zmiana nazwy klasy klucza albo pola zmienia identyfikatory z niego tworzone (jak w `CanonicalKey`).
