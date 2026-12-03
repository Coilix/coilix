# COILIX-00048: Batching zapytań i persisted queries w GraphQL

## Cel

Klient wysyła kilka operacji w jednym żądaniu albo hash zapytania zamiast jego tekstu, a serwer może przyjmować tylko znane zapytania.

## Stan obecny

- COILIX-00025 obsługuje jedną operację na żądanie przez POST i GET.

## Zakres (wstępny)

1. Batching: tablica operacji w jednym POST, kody HTTP i metryki per operacja.
2. Automatyczne persisted queries (hash SHA-256) z magazynem na `10_cache`.
3. Tryb „tylko znane zapytania” z listy wygenerowanej przy buildzie klienta, jako ochrona produkcji obok ograniczenia introspekcji.

## Kryteria akceptacji

Do ustalenia przy omówieniu.

## Poza zakresem

- Subskrypcje.

## Ryzyka i otwarte pytania

- Magazyn hashy przy wielu replikach (cache lokalny czy współdzielony).
