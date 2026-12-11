### Added

- The metrics left out by `coilix.metrics` and the `MetricFilter` beans are neither served at `/metrics` nor sent over OTLP, and dropped tags become views of the SDK that add the series up (COILIX-00057).
- New module `coilix-opentelemetry`: the OpenTelemetry SDK as the `openTelemetry` bean, so the `metrics` bean of the core records for real. The metrics are served at `GET /metrics` of the management server in the Prometheus text format 0.0.4, written by Coilix (counters, gauges and histograms with cumulative buckets), unless `coilix.opentelemetry.prometheus = false`, and sent over OTLP with HTTP with `coilix.opentelemetry.otlp.endpoint`, `interval` and `headers`. `coilix.opentelemetry.service-name` sets the `service.name` (COILIX-00044).

### Changed

- **BREAKING** `OpenTelemetryModule` is an object in the registry `CoilixModules` instead of a class listed in `META-INF/services`; code that created the module with `()` uses the object (COILIX-00050).
