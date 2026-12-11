# COILIX-00057: Metryki cache, Kafki i Keycloaka

## Cel

Metryki frameworka obejmują cache, klientów Kafki i klienta Keycloaka, tak jak żądania HTTP i procesory w COILIX-00044.

## Stan obecny

- COILIX-00044 dał `13_metrics`, `35_opentelemetry`, metryki żądań i procesorów; cache, Kafkę i Keycloaka zostawił na osobny task.

## Zakres

1. **Metryki cache** (zrobione, ADR 0100): `CacheRegistry` w `10_cache`, `CacheMetrics` w `13_metrics` z `coilix_cache_requests_total`, `coilix_cache_loads_total`, `coilix_cache_evictions_total` i `coilix_cache_size`, demo i przewodniki.
2. **Wyłączanie metryk** (zrobione, ADR 0101, wspólne dla wszystkich): `coilix.metrics.disabled` z nazwami i wzorcem `*`, `coilix.metrics.drop-tags` z etykietami odrzucanymi dla metryki i bean `MetricFilter` w kodzie; config i bean się sumują, `35_opentelemetry` zamienia je na widoki SDK.
3. **Metryki klientów Kafki** (zrobione, ADR 0101): wybrane metryki natywne z `metrics()` producentów i konsumentów, obserwowane przy zbieraniu, bez mostu OpenTelemetry w wersji alfa: lag konsumenta (`client`, `group`, `topic`, `partition`), rekordy odebrane i wysłane, błędy i ponowienia wysyłki, średni czas żądania.
4. **Metryki Keycloaka** (zrobione, ADR 0101): `coilix_keycloak_tokens_total{realm,result}` z wynikami weryfikacji tokenów i `coilix_keycloak_requests_duration_seconds{client,operation,status}` dla JWKS, introspekcji, tokenu admina i Admin API, z operacją jako szablonem ścieżki.

## Kryteria akceptacji

- Statystyki każdego otwartego cache z `caches` są w `/metrics` z etykietą `cache`; cache bez statystyk raportuje tylko rozmiar; zamknięty cache znika z metryk.
- Metryka albo grupa z `coilix.metrics.disabled` i z `MetricFilter` nie trafia do `/metrics`, a etykieta z `drop-tags` znika, z wartościami zsumowanymi.
- `/metrics` pokazuje lag i rekordy klientów Kafki demo oraz wyniki tokenów i wywołania Keycloaka.

## Poza zakresem

- Pełny most metryk natywnych Kafki (wymaga biblioteki OpenTelemetry w wersji alfa, ADR 0092).
