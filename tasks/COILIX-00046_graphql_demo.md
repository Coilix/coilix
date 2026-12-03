# COILIX-00046: GraphQL w aplikacji demo

## Cel

Aplikacja demo pokazuje funkcje GraphQL z COILIX-00025 i COILIX-00045 w domenie warsztatu, z testami demo. Wyjątek od reguły „demo w tym samym PR co funkcja” dotyczy tylko serii GraphQL (ADR 0094).

## Stan obecny

- Demo ma domenę warsztatu (`workshop`) z endpointami HTTP.
- Funkcje GraphQL mają testy w swoich modułach, ale nie są użyte w demo.

## Zakres

1. Kontrakt-trait z query i mutacją.
2. Druga warstwa CQRS na magazynie w pamięci: resolver wczytujący encję po `id`, pipeline z zapisem i kopertą odpowiedzi ze zdarzeniami; mutacja i query z wynikiem `Option` i listą.
3. Dwie role widzące różne warianty schematu.
4. `BatchLoader` z testem licznika ładowań.
5. Typ zamknięty (interface lub union, `@oneOf` na wejściu), skalar `@ValueType`, `EditOption`.
6. Test limitu głębokości, GraphiQL włączony w configu demo.
7. Subskrypcja, gdy COILIX-00045 jest gotowy.

## Kryteria akceptacji

1. Każda funkcja widoczna dla programisty z serii GraphQL jest użyta w demo i sprawdzona testem demo.
2. `sbt "demo/run --coilix.cats-effect.exit-after-runners=true"` przechodzi.

## Poza zakresem

- Nowe funkcje frameworka.

## Ryzyka i otwarte pytania

- Kolejność względem COILIX-00045: demo bez subskrypcji może wejść wcześniej, jeśli subskrypcje się opóźnią.
