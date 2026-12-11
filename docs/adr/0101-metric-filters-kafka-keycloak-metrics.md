# 0101: Wyłączanie metryk oraz metryki Kafki i Keycloaka

- Status: proponowana
- Data: 2026-12-08
- Task: COILIX-00057
- Rozwija: 0092 (metryki na OpenTelemetry), 0100 (metryki cache)

## Kontekst

Po metrykach żądań, procesorów i cache framework nie mierzył klientów Kafki ani wywołań Keycloaka, a aplikacja nie mogła pominąć metryk, których nie potrzebuje, ani etykiet o dużej liczbie wartości (np. partycji). Klienci Kafki mierzą się sami (`metrics()`), ale most OpenTelemetry dla nich jest tylko w wersji alfa, którą ADR 0092 odrzucił.

## Decyzja

- **Wyłączanie wspólne dla wszystkich metryk** w `13_metrics`: `coilix.metrics.disabled` (nazwy z `*`) i `coilix.metrics.drop-tags` (etykiety pomijane dla nazw z `*`) w `MetricsSettings` oraz beany `MetricFilter` w kodzie; bean `metricSelection` (`MetricSelection`) sumuje config i filtry. `35_opentelemetry` pomija wyłączone metryki w `CollectingMetricReader` i w eksporterze OTLP (`SelectedMetricExporter`), a pominięte etykiety zamienia na widoki SDK z filtrem atrybutów, więc serie sumują się po ich wartościach. Wyłączanie nie idzie przez widok z agregacją `drop`, bo inny widok pasujący do tej samej metryki i tak by ją zapisał.
- **Metryki Kafki z reporterów klientów** w `29_kafka`, który zależy teraz od `13_metrics`: każdy producent i konsument dostaje w `metric.reporters` `KafkaMetricsReporter`, który przez identyfikator w ustawieniach klienta znajduje `KafkaMetricsRegistry` kontekstu (bean `kafkaMetricsRegistry`) i trzyma metryki klienta, dopóki ten jest otwarty. Bean `kafkaMetrics` obserwuje przy zbieraniu wybrane wartości: `coilix_kafka_consumer_lag{client,group,topic,partition}`, `coilix_kafka_consumer_records_total{client,group,topic}`, `coilix_kafka_producer_records_total`, `_errors_total`, `_retries_total{client,topic}` i `coilix_kafka_request_latency_seconds{client,kind}`. Kafka tworzy reporter sama, poza kontekstem, więc rejestry otwarte w procesie są w mapie po identyfikatorze, a wartości w `AtomicReference`.
- **Metryki Keycloaka** w `33_keycloak`, który zależy teraz od `13_metrics`: bean `keycloakMetrics` (`KeycloakMetrics` na beanie `metrics`) liczy w `KeycloakTokenVerifier` tokeny `coilix_keycloak_tokens_total{realm,result}` (`valid`, `invalid`, `unavailable`; realm `unknown`, gdy token nie pochodzi z dozwolonego realmu) i mierzy `coilix_keycloak_requests_duration_seconds{client,operation,status}`: klienci HTTP źródła kluczy i introspekcji są opakowani (`measured`, realm ze ścieżki jako `client`), a `HttpKeycloakAdminClient` i `RefreshingAdminTokens` mierzą każde wywołanie z nazwą klienta i operacją jako metodą z szablonem ścieżki. `status` to kod HTTP albo `error`, gdy Keycloak nie odpowiedział.

## Konsekwencje

- Wartości Kafki liczy klient, a metryka czyta je przy zbieraniu, więc publikowanie i czytanie nie płacą za metryki. Zamknięty klient znika z metryk razem ze swoim reporterem.
- Konsumenci Kafki podają temat w metrykach z `.` zamienioną na `_`, a producenci bez zmian; Coilix przekazuje nazwy tak, jak podaje je Kafka.
- Tokeny z cache `keycloak-tokens` nie są ponownie sprawdzane, więc `coilix_keycloak_tokens_total` liczy weryfikacje, a nie żądania.
- `29_kafka` i `33_keycloak` ciągną API OpenTelemetry przez `13_metrics`; bez SDK instrumenty nic nie zapisują.
- Pełny most metryk natywnych Kafki zostaje poza zakresem do stabilnej wersji biblioteki OpenTelemetry.
