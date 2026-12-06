# COILIX-00047: Klient HTTP

## Cel

Aplikacja woła inne serwisy przez HTTP nazwanymi klientami z configu, z uwierzytelnianiem serwisowym i metrykami.

## Stan obecny

- `web` ma tylko serwer. `keycloak-admin` ma własnego klienta HTTP dla Admin API.
- Klient z kontraktu-traitu to krok 4 COILIX-00023.

## Zakres (wstępny)

1. Ogólny klient HTTP w `web` (http4s Ember client): nazwani klienci z configu, uwierzytelnianie serwisowe, metryki wywołań.

## Kryteria akceptacji

Do ustalenia przy omówieniu.

## Poza zakresem

- Klient GraphQL.

## Ryzyka i otwarte pytania

- Relacja do klienta z kontraktu (krok 4 COILIX-00023) i do klienta `keycloak-admin`.
