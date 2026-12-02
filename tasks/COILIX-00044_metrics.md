# COILIX-00044: Metryki na OpenTelemetry i zgłaszanie nieznanych wartości

> Zlecone przez opiekuna 2026-12-02: moduł metryk jako składowa frameworka (framework używa, aplikacja dostaje API), ostrzeżenie w logu przy nieznanej wartości otwartego enuma, które da się wyłączyć, i metryka nierozpoznanych wartości. Wybór OpenTelemetry, własny endpoint Prometheusa zamiast eksportera w wersji alfa (ADR 0092).

## Cel

Aplikacja zapisuje własne metryki w `IO` i wystawia je razem z metrykami frameworka dla Prometheusa i przez OTLP. Nazwa, której nie zna żaden przypadek otwartego enuma, nie przechodzi po cichu: trafia do logu i do licznika, na który można ustawić alert.

## Stan obecny

- Zrobiony (ADR 0092):
  - `13_metrics`: `Metrics` z licznikami, wskaźnikami i histogramami na API OpenTelemetry, bean no-op bez SDK, `MetricsExposition`, licznik `coilix_unrecognized_values_total`;
  - `35_opentelemetry`: SDK, własny tekst Prometheusa, OTLP, ustawienia `coilix.opentelemetry`;
  - `web`: `GET /metrics` na porcie zarządzania i `http_server_request_duration_seconds`;
  - `processing`: liczniki shardów `coilix_processing_*`;
  - `UnrecognizedValues` i `SourcePosition` w `common`, zgłoszenia z bindera configu, dekodera JSON i `reportIfOther`;
  - demo (`workshop_jobs_closed_total`, `ServiceTask` przez `reportIfOther`), przewodnik „Metryki” EN/PL.
- Do zrobienia osobno: metryki cache (statystyki Caffeine dla nazwanych cache; `10_cache` leży niżej niż `13_metrics`, więc potrzebny jest rejestr cache czytany przez moduł metryk), metryki klientów Kafki i Keycloaka.

## Kryteria akceptacji

1. Bez modułu `opentelemetry` instrumenty działają i niczego nie zapisują; z nim `GET /metrics` portu zarządzania zwraca tekst Prometheusa z metrykami aplikacji i frameworka.
2. Z `coilix.opentelemetry.otlp.endpoint` metryki idą przez OTLP po HTTP.
3. Nieznana nazwa otwartego enuma z configu, JSON albo `reportIfOther` daje jedno ostrzeżenie na parę enuma i wartości w loggerze `coilix.unrecognized-values` (wyłączanym poziomem loggera) i zwiększa `coilix_unrecognized_values_total`.
4. Demo pokazuje własną metrykę, nieznaną wartość i metryki frameworka w teście.
