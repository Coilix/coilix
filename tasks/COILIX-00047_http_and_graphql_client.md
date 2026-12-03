# COILIX-00047: Klient HTTP i klient GraphQL

## Cel

Aplikacja woła inne serwisy przez HTTP i GraphQL nazwanymi klientami z configu, z uwierzytelnianiem serwisowym i metrykami, a wyniki GraphQL rozróżniają pełne dane, dane częściowe z błędami i brak danych.

## Stan obecny

- `web` ma tylko serwer. `keycloak-admin` ma własnego klienta HTTP dla Admin API.
- Klient z kontraktu-traitu to krok 4 COILIX-00023.

## Zakres (wstępny)

1. Ogólny klient HTTP w `web` (http4s Ember client): nazwani klienci z configu, uwierzytelnianie serwisowe, metryki wywołań.
2. `GraphQLClient` w `web-graphql` na tym kliencie: zapytanie i zmienne, wynik `EitherIO[GraphQLClientError, GraphQLResult[A]]`, który rozróżnia `data` z wartością, `data: null` z `errors` i brak `data` (błąd żądania).
3. Typowane zapytania z dokumentów generowanych tak jak w `GraphQLTestClient`.

## Kryteria akceptacji

Do ustalenia przy omówieniu.

## Poza zakresem

- Subskrypcje po stronie klienta.

## Ryzyka i otwarte pytania

- Relacja do klienta z kontraktu (krok 4 COILIX-00023) i do klienta `keycloak-admin`.
