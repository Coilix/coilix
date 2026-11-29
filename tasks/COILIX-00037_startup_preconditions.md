# COILIX-00037: Warunki startu wnoszone przez moduły

> Pomysł opiekuna z 2026-11-28, do omówienia przed projektem: aplikacja powinna móc sprawdzić przed rozpoczęciem pracy, czy świat zewnętrzny jest gotowy, np. czy na Kafce są wszystkie tematy, zanim procesory zaczną konsumpcję. Moduł (kafka, data, web…) wnosi własne warunki do aplikacji, niekoniecznie wpięte na sztywno, a start zależy od ich spełnienia.

## Problem

- `@PostConstruct` i beany z `Resource` przygotowują jeden komponent, ale nie mówią, czy aplikacja jako całość może zacząć pracę. Kontrola w `@PostConstruct` rzuca wyjątek bez wspólnego raportu, bez ponawiania i bez wpływu na readiness.
- Dziś procesor Kafki bez tematu czeka na zatrzymanie i loguje ostrzeżenie (ADR 0060), a brak tematu wychodzi dopiero w logach.

## Szkic do omówienia

- Bean-kontrakt, np. `StartupPrecondition` z nazwą i `check: IO[...]`, zbierany z kontekstu jak `HealthIndicator`. Moduły dodają swoje warunki beanami, aplikacja może dodać własne albo wyłączyć wbudowane kluczem configu.
- Moment: po zbudowaniu kontekstu, przed fazą, w której startują procesory, runnery i (w przyszłości) serwer HTTP. Do ustalenia, czy to osobna faza cyklu życia, czy warunek gotowości tych faz.
- Polityka per warunek albo globalnie: przerwij start (błąd typowany w `StartupError`, ADR 0050), czekaj z ponawianiem do limitu (temat tworzy inna usługa), albo tylko zgłoś (readiness `Down`, wskaźnik jak `StartupHealthIndicator`).
- Jeden raport ze wszystkimi niespełnionymi warunkami zamiast pierwszego wyjątku.

## Przykładowe warunki modułów

- `kafka` / `processing-kafka`: tematy procesorów i publikacji istnieją (albo są tworzone, gdy config na to pozwala), liczba partycji zgadza się ze slotami, klienci łączą się z brokerami.
- `data`: baza osiągalna, migracje zastosowane.
- `web`: port wolny, zależne usługi HTTP odpowiadają (opcjonalnie).
- `cluster`: tożsamość repliki spójna z liczbą replik.

## Do ustalenia

1. Granica między warunkiem startu a wskaźnikiem zdrowia: warunek blokuje start, wskaźnik opisuje stan w trakcie działania. Czy ten sam kontrakt ma obie role.
2. Czy warunek ma dotyczyć tylko komponentów, które go potrzebują (np. procesor czeka na swój temat, reszta aplikacji startuje), czy całej aplikacji.
3. Relacja do `ApplicationRunner` i `ContextLifecycleListener`, żeby nie powstała kolejna równoległa droga.
