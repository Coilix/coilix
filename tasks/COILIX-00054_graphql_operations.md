# COILIX-00054: Zapytania i mutacje GraphQL z adnotacji nad metodami

> Do omówienia: kształt API wymaga grillowania z opiekunem przed opisaniem zakresu.

## Cel

Aplikacja deklaruje proste zapytania i mutacje GraphQL adnotacjami nad metodami klas, a typy argumentów i wyników biorą się z uchwytów COILIX-00025 (`InputObject`, `OutputObject`, `ContextObject`).

## Stan obecny

- `38_graphql` daje tylko modelowanie typów (ADR 0097); schemat i wykonywanie zapytań aplikacja pisze sama na API Sangrii.

## Zakres (wstępny)

Do ustalenia na grillu: adnotacje, odkrywanie klas, kontekst zapytania, błędy, wynik w `IO`, wystawienie przez HTTP.

## Kryteria akceptacji

Do ustalenia przy omówieniu.
