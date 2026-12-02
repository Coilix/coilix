# 0092: Metryki na API OpenTelemetry i własny endpoint Prometheusa

- Status: proponowana
- Data: 2026-12-02
- Task: COILIX-00044
- Rozwija: 0018 (poziomy modułów), 0042 i 0043 (model efektów), 0091 (otwarte enumy)

## Kontekst

Aplikacje na Coilix potrzebują metryk: liczników, wskaźników i histogramów własnej pracy, a także metryk frameworka (żądania HTTP, procesory tła). Otwarte enumy z ADR 0091 trzymają nieznaną nazwę w `Other`. Dzięki temu nowa wartość z innego systemu nie zatrzymuje aplikacji, ale też nikt się o niej nie dowiaduje, jeśli nie zostanie zgłoszona.

Wybór biblioteki: OpenTelemetry Java ma stabilne API, SDK metryk i eksporter OTLP. API zapisuje synchronicznie i tanio, a bez SDK jest no-op. Eksporter dla Prometheusa (`opentelemetry-exporter-prometheus`) jest wydawany tylko jako alfa i ma własny serwer HTTP.

## Decyzja

- **Moduł rdzenia `13_metrics`** (`coilix-metrics`) zależy tylko od `opentelemetry-api`. Daje API w `IO`: trait `Metrics` z `counter`, `gauge` i `histogram`, instrumenty `MetricCounter`, `MetricGauge` i `MetricHistogram` (z `timed` i `recordDuration` w sekundach) z tagami jako parami tekstów. `OpenTelemetryMetrics` zapisuje przez `Meter`, a każda metoda tylko zawiesza synchroniczne wywołanie w `IO`. Bean `openTelemetry` to `OpenTelemetry.noop()`, gdy żaden inny bean go nie daje, więc kod frameworka i aplikacji zawsze zapisuje metryki, a koszt bez SDK jest pomijalny. `Metrics.noop` służy kodowi poza kontekstem.
- **Moduł funkcji `35_opentelemetry`** (`coilix-opentelemetry`) daje SDK jako bean `openTelemetry` (zasób zamykany z kontekstem, który przy zamknięciu wysyła ostatnie metryki), ustawienia `coilix.opentelemetry` (`service-name`, `prometheus`, `otlp.endpoint`, `otlp.interval`, `otlp.headers` jako `Secret`) i opcjonalny eksporter OTLP po HTTP na nadawcy JDK, bez okhttp.
- **Własny tekst Prometheusa zamiast alfy.** `CollectingMetricReader` to czytnik SDK, który zbiera metryki na żądanie (sumy kumulatywne), a `PrometheusText` pisze format tekstowy 0.0.4: `# HELP`, `# TYPE`, liczniki dla sum monotonicznych, wskaźniki dla pozostałych, histogramy z kumulatywnymi `_bucket` do `+Inf`, `_sum` i `_count`, nazwy oczyszczone ze znaków spoza `[a-zA-Z0-9_:]`. Mamy pełną kontrolę nad formatem i nie zależymy od niestabilnego artefaktu.
- **`MetricsExposition`** w `13_metrics` to kontrakt tekstu dla systemu monitoringu. `web` zależy od `metrics` (rdzeń) i serwuje bean tego typu pod `GET /metrics` portu zarządzania, więc moduł integracyjny `web` z `opentelemetry` nie jest potrzebny.
- **Metryki frameworka:** `web` zapisuje `http_server_request_duration_seconds` z tagami `method`, `route` (szablon ścieżki albo `<unmatched>`, żeby nieznane ścieżki nie mnożyły serii) i `status`. `processing` eksportuje liczniki każdego sharda (`coilix_processing_*_total` i histogram kroków) z tagami `processor` i `shard`. Cache (moduł 10, niższy niż 13) dostanie metryki w osobnej zmianie.
- **Nieznane wartości otwartych enumów:** `UnrecognizedValues` w `01_common` zbiera zgłoszenia z kodu synchronicznego bez kontekstu (binder configu z kluczem, dekoder JSON ze ścieżką, `reportIfOther` z plikiem i linią przez makro `SourcePosition`). Każda para enuma i wartości dostaje jedno ostrzeżenie w loggerze `coilix.unrecognized-values`, które wyłącza poziom tego loggera. Każde zgłoszenie trafia do słuchaczy, a moduł metryk liczy je w `coilix_unrecognized_values_total{kind,value}`. Pamięć par i serii ma limity (1000 par ostrzeżeń, 100 wartości na enum, dalej `value="<other>"`).

## Konsekwencje

- Nowy moduł rdzenia i nowa grupa wydań `opentelemetry`. `web` i `processing` zależą od `metrics`.
- Kod, który zapisuje metryki, nie wie, czy aplikacja je wystawia. Aplikacja z własnym SDK daje bean `OpenTelemetry`.
- Format Prometheusa utrzymujemy sami. Nowe typy danych SDK (np. histogramy wykładnicze) trzeba dopisać do `PrometheusText`, zanim zaczniemy ich używać.
- `UnrecognizedValues` to stan na poziomie JVM: dwa konteksty w jednej JVM dzielą ostrzeżenia, a liczy każdy kontekst, który słucha.
