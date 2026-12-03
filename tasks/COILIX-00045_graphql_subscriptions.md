# COILIX-00045: Subskrypcje GraphQL w drodze CQRS (`CqrsSubscription`)

> Do omówienia: szczegóły subskrypcji opiekun chce ustalić osobno. Poniżej tylko kierunek z projektu GraphQL (ADR 0094).

## Cel

Aplikacja wystawia subskrypcje GraphQL jako klasy CQRS, na tym samym szkielecie co query i mutacje z COILIX-00025. Kontrakt-trait nie ma subskrypcji.

## Stan obecny

- COILIX-00025 daje szkielet CQRS, filtr wariantów i okrojony kontekst.
- Strumienie i WebSocket w `web` to krok 3 COILIX-00023.

## Zakres (wstępny)

1. `CqrsSubscription[Self, O, ReadCtx]` z `subscribe(input)(using ReadCtx): EitherIO[E, fs2.Stream[IO, O]]`: sprawdzenia przed otwarciem strumienia jako typowany błąd, elementy przez filtr pól wariantu, opcjonalny `InputResolver`.
2. Własny `SubscriptionStream` Sangrii dla `fs2.Stream[IO, _]`.
3. Protokół graphql-ws w `37_web_graphql`: `connection_init` z tokenem (Principal, kontekst i wariant ustalane raz), `complete`, ping/pong.
4. Klient testowy WebSocket.

## Kryteria akceptacji

Do ustalenia przy omówieniu.

## Poza zakresem

- Subskrypcje w kontrakcie-traicie.

## Ryzyka i otwarte pytania

- Zachowanie przy zmianie uprawnień w trakcie strumienia, limity liczby subskrypcji, ponowne łączenie.
- Wymaga kroku 3 COILIX-00023 (WebSocket w `web`).
