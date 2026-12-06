# COILIX-00049: Warstwa danych, Elasticsearch i dynamiczne zapytania

> Do omówienia: zakres wymaga osobnego projektowania z opiekunem.

## Cel

Aplikacja opisuje encje i ich magazyn raz, a framework daje repozytoria, język zapytań i implementację na Elasticsearch.

## Stan obecny

- Moduł `20_data` jest pusty; mapowanie kolumn typów wartości z COILIX-00022 czeka na niego.

## Zakres (wstępny)

1. Deskryptory encji, SPI magazynu i repozytorium w `IO`, język zapytań.
2. Moduł Elasticsearch jako pierwsza implementacja.
3. Paginacja kursorem dla zapytań repozytorium.

## Kryteria akceptacji

Do ustalenia przy omówieniu.

## Poza zakresem

- Operacje zbiorcze jako mechanizm frameworka (to zwykła mutacja zapisująca zlecenie zbiorcze).

## Ryzyka i otwarte pytania

- Podział na `data` (SPI) i moduły implementacji; transakcje i spójność odczytu po zapisie w Elasticsearch.
