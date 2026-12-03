# COILIX-00049: Warstwa danych, Elasticsearch i dynamiczne zapytania

> Do omówienia: zakres wymaga osobnego projektowania z opiekunem.

## Cel

Aplikacja opisuje encje i ich magazyn raz, a framework daje repozytoria, język zapytań i implementację na Elasticsearch, na których buduje się druga warstwa CQRS z COILIX-00025.

## Stan obecny

- Moduł `20_data` jest pusty; mapowanie kolumn typów wartości z COILIX-00022 czeka na niego.
- Szkielet CQRS z COILIX-00025 nie zależy od warstwy danych.

## Zakres (wstępny)

1. Deskryptory encji, SPI magazynu i repozytorium w `IO`, język zapytań.
2. Moduł Elasticsearch jako pierwsza implementacja.
3. Dynamiczne zapytania GraphQL budowane z deskryptorów encji (filtry, sortowanie) przez `FieldGenerator` z COILIX-00025.
4. Relay (`Connection`, `Edge`, `PageInfo`) i paginacja kursorem dla dynamicznych zapytań, przez `given QueryCardinality` dla strony wyników.
5. Gotowe resolvery i pipeline'y drugiej warstwy CQRS na repozytorium.

## Kryteria akceptacji

Do ustalenia przy omówieniu.

## Poza zakresem

- Operacje zbiorcze jako mechanizm frameworka (to zwykła mutacja zapisująca zlecenie zbiorcze).

## Ryzyka i otwarte pytania

- Podział na `data` (SPI) i moduły implementacji; transakcje i spójność odczytu po zapisie w Elasticsearch.
