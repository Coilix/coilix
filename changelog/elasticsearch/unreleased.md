### Added

- New module `coilix-elasticsearch`: the `entityRepository` bean keeps the entities of `coilix-entity` in Elasticsearch, with strict mappings derived from their types by `ElasticsearchDocument.derived`, writes that check the revision of the document, pages with cursors, streams from one point in time and bulk writes. The beans exist when `coilix.elasticsearch.clusters.default` is configured; each cluster has its own credentials, prefix, limits of concurrent reads and writes, and retries of requests answered with `429` or `503` (COILIX-00049).
- The application checks the indexes of its entity types and sequences when it starts and lists every missing index and field; `coilix.elasticsearch.install-on-start` creates them, and `IndexInstaller` does it from code (COILIX-00049).
- Entity types can split documents into indexes by day, week, month, quarter or year, and keep documents read by identifier in a cache, cleared on every replica by a write; `coilix.caches."entity:<type>"` replaces its settings (COILIX-00049).
- `searchAll` searches several entity types of one cluster in one request, sorted together, with results typed by what the types have in common; a field that one of them lacks or maps otherwise fails the search with `FieldNotShared` (COILIX-00049).
- The `sequences` bean gives out the numbers of `Sequence`s, unique among replicas, one by one or in blocks (COILIX-00049).
- Metrics `coilix_elasticsearch_*`, `coilix_sequence_*` and `coilix_entity_change_listener_failures_total` (COILIX-00049).
- New module `coilix-elasticsearch-testkit`: `ElasticsearchSuite` runs tests in a context with Elasticsearch in a container, with new, empty indexes for each test, and `withElasticsearch` does the same for a `CoilixTestSetup` (COILIX-00049).
