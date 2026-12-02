# COILIX-00036: Alias `ResourceIO` i cykl życia serwisów

> Uwaga opiekuna z 2026-11-28: skoro `Resource[IO, X]` jest wszędzie, wspólny niskopoziomowy alias (`ResourceIO[X]` albo `RIO[X]`) usunie powtarzany zapis. Chce też serwisu ze startem i zatrzymaniem zamienianego w zasób, ale bez generyczności po klasie typu efektu.

## Stan

Zrobiony (ADR 0062): alias `ResourceIO` w `common` i w API modułów, trait `ServiceLifecycle` ze `start`/`stop` w `IO`, który kontener traktuje jak metody `@PostConstruct`/`@PreDestroy` zwracające `IO[Unit]` (bean z `Resource` zostawia je zasobowi), oraz `ResourceIO.lifecycle`/`lifecycleEval` poza kontenerem. Demo: `DiagnosticStation`, przewodnik cats-effect: przykład `ShippingRates`.

## Cel

- Jeden alias typu w `common`, np. `type ResourceIO[A] = Resource[IO, A]`, używany w API Coilix, beanach z `Resource` i w kodzie aplikacji.
- Serwis z inicjalizacją i zamknięciem deklaruje je jako metody w `IO`, a Coilix robi z niego `Resource` bez ręcznego `Resource.make`.

## Wzór

Serwis implementuje start i zatrzymanie, a jedno wywołanie robi z niego zasób, który startuje przy pozyskaniu i zatrzymuje przy zwolnieniu.

## Zakres

1. Wybór nazwy aliasu (`ResourceIO` czy `RIO`; `RIO` koliduje z nazwami w ZIO i może mylić) i miejsce w `common`.
2. Zamiana `Resource[IO, _]` na alias w publicznym API modułów, przewodnikach i demo; zmiana źródłowo zgodna, bo alias jest tym samym typem.
3. Trait cyklu życia na konkretnym `IO` (np. `init: IO[Unit]`, `close: IO[Unit]`), bez parametru klasy typu i bez `Self`/`NotSingleton`, z konstruktorem `Resource` w obiekcie towarzyszącym. Do sprawdzenia, czy kontener ma rozpoznawać taki trait w beanach sam, obok `@PostConstruct`/`@PreDestroy` i beanów z `Resource`.

## Do ustalenia

1. Relacja traitu cyklu życia do `@PostConstruct`/`@PreDestroy` i `ContextLifecycleListener`, żeby nie było trzech dróg do tego samego. Wstępna ocena z 2026-11-28: w kontenerze `@PostConstruct`/`@PreDestroy` i beany z `Resource` już to załatwiają, więc trait ma sens najwyżej dla serwisów składanych poza kontenerem (testy, biblioteki). Alias `ResourceIO` jest niezależny i wart zrobienia.
2. Kontrole przed rozpoczęciem pracy całej aplikacji (np. tematy Kafki) to inna potrzeba niż cykl życia jednego serwisu: COILIX-00037.
