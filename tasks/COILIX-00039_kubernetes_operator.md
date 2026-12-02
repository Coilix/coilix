# COILIX-00039: Operator Kubernetes dla stacku Coilix

> Zapowiedź opiekuna z 2026-11-30: stack będzie miał operatora. Aplikacja Coilix to pod, który może być podem z API albo podem z procesorami.

## Cel

Operator zarządza całym stackiem aplikacji Coilix w klastrze Kubernetes z jednego zasobu: tworzy workloady podów API i grup procesorów, ich usługi, konfigurację i sekrety, a pody wiedzą od niego, do której grupy należą i jak znaleźć pozostałe.

## Wzór

CRD stacku (wersja, rejestr obrazów, wspólne zmienne, aplikacje) z rodzajami komponentów (API, frontend, procesory, instalator, katalog) i kolejnością wdrażania. Komponent API to bezstanowy workload z portem HTTP i sondami `/health/ready` i `/health/live`. Grupa procesorów to StatefulSet z `replicas`, numerem poda z etykiety `apps.kubernetes.io/pod-index` i liczbą węzłów w zmiennej środowiskowej. Zmiana liczby replik grupy to skalowanie do zera i z powrotem. Do tego planowanie zmian, odcisk stacku, czekanie na gotowość, odczyt sekretów, panel administracyjny.

## Zakres (szkic, do omówienia)

1. CRD stacku Coilix: obraz aplikacji, komponenty `api` (Deployment, HPA, Ingress, sondy z modułu zdrowia) i grupy `processors` (StatefulSet, headless service, liczba replik), wspólna konfiguracja i sekrety.
2. Konfiguracja podów od operatora: `coilix.cluster.group`, tożsamość w grupie (`stateful-set` z `pod-index`), liczba replik grupy, adresy usług headless grup dla wykrywania członków, port i sekret klastra (gRPC), włączenie procesorów per grupa (`coilix.processors.<nazwa>.enabled`).
3. Kilka grup procesorów z własną liczbą replik i zasobami (np. ciężkie na 3 replikach, lekkie na 2). Zmiana liczby replik albo shardów grupy to zatrzymanie całej grupy i podniesienie jej od nowa; dynamicznego reshardingu nie będzie (decyzja opiekuna z 2026-11-30, ADR 0066).
4. Endpointy zdrowia dla sond: zdrowie z `09_diagnostics` przez HTTP w podzie API (COILIX-00023) i lekki serwer sond w podzie procesorów bez modułu `web`.
5. Język i miejsce operatora: aplikacja Coilix (dogfooding: `kafka`, `cluster`, procesory) w osobnym module albo repozytorium.

## Zależności

- COILIX-00027: grupy podów i członkowie ze statycznej konfiguracji od operatora (ADR 0066) i `cluster-grpc`.
- COILIX-00023 (HTTP) dla podów API i sond.
- COILIX-00030 (zdrowie) dla sond.

## Status

Do omówienia z opiekunem, nie implementować bez ustaleń.
