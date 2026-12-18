# COILIX-00049: Encje i repozytorium na Elasticsearch

> Zakres ustalony z opiekunem na grillu 2026-12-08…2026-12-11. Model autoryzacji (przypisania, tenant, repozytorium zabezpieczone) jest osobnym taskiem; tu zapis wypełnia pola `access`, a zapytania idą jako system.

## Cel

Aplikacja opisuje encję raz, w kodzie, a framework daje typowane id, repozytorium w `IO` z rewizjami, stronicowaniem i strumieniem, język zapytań, mapowania Elasticsearch wyprowadzane z typów, sekwencje, cache encji i partycjonowanie czasowe.

## Stan obecny

- `20_data` jest pusty; mapowanie kolumn typów wartości z COILIX-00022 czekało na niego.
- Request id w `web` to UUID (`WebPipeline.requestIdOf`).

## Decyzje

### Moduły

- `01_common`: generator id `dev.coilix.common.id`: losowe uporządkowane czasem, deterministyczne z klucza kanonicznego, kubełek partycjonowania. Używany też jako request id w `web`.
- `14_entity` (rdzeń, bez circe i bez ES): encja, typowane id, `Stored`/`DocumentInfo`, ustawienia encji, zapytania jako dane, `Page`/`Cursor`, `Change` i `EntityChangeListener`, `Sequences`, `AccessHierarchy`, `owner`/`participants`, partycjonowanie.
- `40_elasticsearch`: integracja ES i `json` (dokumenty z uchwytów `json`, klient elastic4s na `client-http4s` z Emberem i `json-circe`). Zależy od `14_entity`, `10_cache`, `13_metrics`, `07_cluster`. `39` zostaje dla `39_graphql_web` z COILIX-00054.
- `20_data` znika; `38_graphql` bierze skalary id z `14_entity`.

### Id i typ encji

- Id: maskowany kod typu + rdzeń + kubełek. Kod typu to ręczny numer w ustawieniach encji, unikalny (sprawdzane przy starcie, błąd typowany). `legacyNames` zostają.
- Id deterministyczne z klucza encji (strategie kubełka: własny albo rodzica) albo losowe uporządkowane czasem.

### Dokument

- `Stored[E](entity, document: DocumentInfo)`: w ES jeden JSON, przy odczycie dzielony na encję i dane dokumentu. `createdAt/By`, `modifiedAt/By` i `access` wypełnia system; encja może z nich zrezygnować.
- `seqNo`, `primaryTerm`, wersja i indeks nie trafiają do `_source`: są dokładane do `document` przy odczycie (także dla encji bez pól dokumentu).
- `access`: encja deklaruje `owner(e): Option[AccessNode]` i `participants(e): Set[AccessNode]`, bean `AccessHierarchy` (aplikacji, domyślnie bez przodków) daje ścieżki; zapis wypełnia `access.owner`, `access.path` (korzeń → owner), `access.participants` i `access.participantPaths`. Wzorce dostępu są zawsze względne od ownera. Framework nie zna organizacji, tylko węzły drzewa.

### Repozytorium

- Jedno globalne repozytorium dla zarejestrowanych typów encji, kierujące żądania do klastra encji.
- Bez repozytorium per typ: `EntityRepository` bierze typ encji z argumentu. Encja implementuje `Entity` z `type Self`, a id implementuje `EntityId` z `type Target` i `entityType`, więc wyniki są typowane typami zależnymi (`get(id): IO[Option[Stored[id.Target]]]`, `insert(entity): Change[entity.Self]`). Operacje na kolekcjach i na `Stored[E]` są generyczne po `E <: Entity.Of[E]`, a wyszukiwanie podaje `EntityType` wprost (`search(Order, Search(...))`).
- Wyszukiwanie przez wiele typów naraz (krok 6, ustalone 2026-12-18): `searchAll[T <: Entity](types: List[EntityType[? <: T, ?]], search)` z typami podanymi jawnie w wywołaniu, bez brania ich z rejestru. `T` to wspólny trait encji z polami `SearchField` w obiekcie towarzyszącym, więc wynik to `PageResult[T]`, a każdy element zna swój typ przez `entity.entityType` (rozpoznany po indeksie trafienia). Zapytanie i sortowanie mogą użyć każdego pola, które wszystkie typy mapują tak samo (pola traitu, `document.*`); pole, którego brakuje albo które ma inne mapowanie, to `FieldNotShared` przed wysłaniem. Pusta lista to `NoEntityTypes`, typy z różnych klastrów to `ClustersDiffer`.
- `insert` z `op_type=create` → `AlreadyExists`; `update(stored)` zawsze z `if_seq_no`/`if_primary_term` → `ConcurrentModification(id, expected)` w `EitherT`, bez ponawiania; `modify(id)(E => E)` i `modifyStored` czytają, zmieniają i zapisują z N ponowieniami z configu, ponowienie czyta z pominięciem cache.
- Każdy zapis zwraca `Change[E](kind: Created | Updated | Deleted, before, after)`; beany `EntityChangeListener` są wołane po udanym zapisie, ich błąd jest logowany i liczony, nie cofa zapisu.
- Zapytania jako dane: tekstowy DSL, ścieżki `SearchField` deklarowane w companionie (z polami dokumentu), `NativeQuery` jako wyjście. W tej wersji zapytania idą jako system.
- `Page.first(n, after)` na `search_after` bez PIT, kursor nieprzezroczysty (base64 wartości sortowania); `Page.offset(from, size)` do 10 000, powyżej błąd typowany; `stream(query): fs2.Stream` na PIT i `search_after`, PIT zamykany `bracket`. Framework zawsze dopisuje sortowanie po `id` na koniec, o ile nie jest już ostatnie.
- `insertAll`/`upsertAll` i `sink` (`fs2.Pipe`) przez `_bulk` w paczkach (`bulk.max-docs`, `bulk.max-bytes`, `parallelism`).

### Mapowania i instalacja

- Mapowanie z typu w czasie kompilacji: `String` → `keyword`, `@Text` → `text` z podpolem `keyword`, liczby, daty, enumy i typowane id → `keyword`, kolekcja `AnyVal` → typ bazowy, kolekcja obiektów → `nested` (`@Flattened` → `object`), `@NotIndexed` → `index: false`. Pola `document` od frameworka, `dynamic: strict`, ręczne nadpisanie fragmentu w ustawieniach encji.
- Alias `{prefix}-{encja}` → indeks `…-v1`; repozytorium pisze i czyta przez alias.
- Instalator tylko dopisuje (brak indeksu → założenie, nowe pola → `put mapping`, zmiana typu → błąd typowany z różnicami; reindex osobno). Aplikacja przy starcie tylko sprawdza alias i mapowanie (`StartupError`); `coilix.elasticsearch.install-on-start` instaluje w aplikacji (dev, testy).

### Partycjonowanie czasowe

- `partitioning` w ustawieniach encji: `Single` (domyślnie), `Day`, `Week`, `Month`, `Quarter`, `Year`; UTC, tygodnie ISO, sufiksy sortowalne (`2026-12-11`, `2026-W50`, `2026-12`, `2026-Q4`, `2026`).
- Partycja z czasu w id, więc wymaga id losowego uporządkowanego czasem (inaczej błąd startu). Instalator zakłada szablon `{alias}-*`; `get` idzie do wyliczonego indeksu, `update` do indeksu z `Stored`, zapytania przez alias. Retencja poza zakresem.

### Sekwencje

- `Sequences` w `14_entity` (`next`, `nextBatch`, `current` z `using SequenceScope`; `reset` tylko systemowo). `Sequence` jako wartość w kodzie (`Sequence.forEntity[E]`, nazwa z zasięgiem `Global` | `PerTenant` (domyślny) | `PerOrganization`, klaster), unikalność nazw przy starcie.
- ES: indeks `{prefix}-sequences` z jednym shardem, skryptowy upsert z `retry_on_conflict`; opcjonalny `blockSize` (domyślnie 1). Bez gwarancji braku dziur.
- Reszta bloku jest w pamięci repliki; `reset` czyści ją na wszystkich replikach (`ClusterClient.broadcast`). Brak indeksu sekwencji przy starcie to błąd typowany, jak brak indeksu encji.

### Cache encji

- Opt-in w ustawieniach encji (`EntityCache(maxSize, ttl)`, nazwa `entity:{typ}`) na `10_cache`, tylko `get`/`getMany`. W cache surowe `Stored[E]`, filtr dostępu po wyjęciu.
- Zapis czyści wpis lokalnie i rozgłasza unieważnienie po id przez `ClusterClient.broadcast`, bez wkładania nowej wartości.
- Zapis czeka na odpowiedzi replik najwyżej `coilix.cluster.request-timeout`; replika, która nie odpowie, jest logowana i nie cofa zapisu (granicą jest wtedy `ttl`). Odczyt rozpoczęty przed zapisem nie wkłada starej wersji do cache. `coilix.caches."entity:{typ}"` nadpisuje rozmiar i czas z kodu.

### Klastry i współbieżność

- `coilix.elasticsearch.clusters.{nazwa}`: `uris`, `auth` (basic, API key, brak), `prefix`, `refresh`, TLS, timeouty, `concurrency.reads`/`writes`, pula połączeń Embera (co najmniej `reads + writes`, sprawdzane przy starcie), `bulk`, ponawianie.
- Encja i sekwencja wskazują klaster (`default`, gdy nie podano; nieznany klaster to błąd startu). `ElasticsearchClients.client(nazwa)`, a klient `default` jest od razu beanem primary.
- Przegrody per klaster (dwa `Semaphore[IO]` dla odczytów i zapisów) zamiast pul wątków; paczka `_bulk` bierze jedno pozwolenie zapisu. 429 i 503 → odczekanie wykładnicze z jitterem, w `_bulk` ponawiane tylko odrzucone pozycje.

### Metryki

- `coilix_elasticsearch_requests_total{cluster, entity, operation, outcome}`, `coilix_elasticsearch_request_duration_seconds{cluster, entity, operation}`, `coilix_elasticsearch_bulk_items_total{cluster, entity, outcome}`, `coilix_elasticsearch_retries_total{cluster, entity, reason}`, `coilix_elasticsearch_permit_wait_seconds{cluster, kind}`, `coilix_elasticsearch_permits_in_use{cluster, kind}`, `coilix_sequence_values_total{cluster, sequence}`, `coilix_sequence_block_refills_total{cluster, sequence}`, `coilix_entity_change_listener_failures_total{entity, listener}`.
- Bez etykiet tenanta i organizacji; surowy klient daje `entity="none"`. Cache encji ma metryki `10_cache`.

### Testy i demo

- Testy modułu na testcontainers (jeden węzeł, jeden kontener na JVM). Izolacja per test: każdy test ma własny `runId`, indeksy `{runId}-{encja}` (też sekwencje) są zakładane dla encji, których używa, i usuwane po teście. W testach `install-on-start` i `refresh=immediate`.
- `ElasticsearchTestkit` jako osobny artefakt testowy `41_elasticsearch_testkit`, bez atrapy w pamięci.
- Demo bez środowiska: encje `Vehicle`, `ServiceOrder`, `FaultReading` i serwisy kompilują się w demo, moduł aktywuje się tylko przy skonfigurowanym klastrze, testy demo sprawdzają logikę bez ES (mapowania, id i partycje, `access`, unikalność kodów i sekwencji, walidację startu). Wyjątek od reguły demo trafia do CLAUDE.md.

## Kroki

1. Generator id w `01_common` i request id w `web`.
2. `14_entity`: model encji, id, dokument, `access`, zapytania, strony, zmiany, sekwencje, partycjonowanie; usunięcie `20_data`, skalary id w `38_graphql`.
3. `40_elasticsearch`: klienci i config, przegrody, mapowania, instalator i kontrola startu, repozytorium (odczyt, zapis z rewizją, zapytania, `stream`, `_bulk`).
4. Partycjonowanie, sekwencje, cache encji z unieważnianiem, metryki.
5. `ElasticsearchTestkit`, demo, przewodnik EN/PL w `99_docs`, ADR, CLAUDE.md.
6. Wyszukiwanie przez wiele typów naraz (`searchAll`).

## Kryteria akceptacji

1. Encja zadeklarowana w kodzie dostaje mapowanie, alias i (z `install-on-start` albo instalatorem) indeks; start bez indeksu albo z brakującym polem kończy się błędem typowanym.
2. Równoległe `update` tej samej rewizji: jeden wygrywa, drugi dostaje `ConcurrentModification`; `modify` kończy się sukcesem po ponowieniu.
3. `Page.first` przechodzi przez wszystkie dokumenty przy remisach sortowania bez pominięć i duplikatów; `stream` zamyka PIT także po przerwaniu.
4. Encja partycjonowana trafia do indeksu z czasu id, a `get` czyta ją bez zapytania.
5. Sekwencja wydaje unikalne numery przy współbieżnych wywołaniach, z `blockSize` i bez.
6. Zapis czyści cache encji na wszystkich replikach.
7. 429 z ES jest ponawiany, a metryki pokazują żądania, ponowienia i przegrody.
8. Demo kompiluje się z encjami i startuje bez ES; testy demo przechodzą bez Dockera.
9. `searchAll` czyta dokumenty kilku typów jedną stroną z kursorami, każdy jako jego własny typ, i odrzuca pole, którego któryś typ nie ma albo mapuje inaczej.

## Poza zakresem

- Repozytorium zabezpieczone, przypisania, tenant i nagłówek organizacji (task modelu autoryzacji).
- Kafka, historia zmian i outbox (osobny task „historia i zdarzenia zmian”).
- Reindex, retencja partycji, typowane pola zapytań z makr, filtry GraphQL z mapowania.
- Operacje zbiorcze jako mechanizm frameworka (to zwykła mutacja zapisująca zlecenie zbiorcze).
