# COILIX-00025: GraphQL na Sangrii (`sangria`, `web-graphql`)

> Szkic do doszlifowania. Kierunek uzgodniony z opiekunem 2026-11-18, zakres trzeba doprecyzować po COILIX-00023 i COILIX-00024.

## Cel

Aplikacja wystawia API GraphQL nad modułem HTTP. Typy GraphQL powstają z tego samego deklaratywnego opisu typu co kodeki JSON (COILIX-00024), więc pole usunięte z JSON-a nie pojawia się w schemacie, a interfejsy mają ten sam kształt w obu formatach.

## Stan obecny

- Potrzebne makra Sangrii: typy `ObjectType`, `InputObjectType`, `InterfaceType` z case class i traitów, skalary dla typów wartości i `EditOption` jako input object.
- Warstwa GraphQL potrzebuje executorów query, mutation i subscription, obsługi błędów i budowy schematu z dostawców pól; relay, operacje bulk i klient są opcjonalne.
- Zmiany pól nie mogą być opisywane osobno dla JSON i dla Sangrii.

## Zakres (wstępny)

1. Moduł GraphQL nad `json` z uchwytami `InputObject`, `OutputObject` i `ValueObject` (ADR 0072): interpretacja `Shape` z `common` (COILIX-00024) na typy Sangrii; skalary dla `@ValueType`, enumy dla `@Enumerated`, input object dla `EditOption`.
2. Interfejsy: forma domyślna typu zamkniętego (obiekt z jednym polem nazwanym od przypadku, ADR 0093) jako `@oneOf` input object po stronie wejścia i `InterfaceType`/union po stronie wyjścia.
3. Moduł integracyjny `web-graphql` (`web`, `sangria`, `circe`): endpoint `/graphql` (query i mutation przez POST), subskrypcje przez WebSocket (graphql-ws) albo SSE.
4. Schemat składany z beanów dostarczających pola , kontekst GraphQL budowany z kontekstu żądania i `Principal`, a pola sprawdzane adnotacjami `@Public`/`@RolesAllowed`/`@Requires` z COILIX-00040.
5. Mapowanie błędów na odpowiedź GraphQL, w tym naruszeń `Validator` z kodami z ADR 0013.

## Kryteria akceptacji

Do ustalenia po prototypie. Minimum:

1. Typ z `EncodingSupport` ma w schemacie GraphQL te same pola co w JSON.
2. Query, mutation i subskrypcja działają w demo.

## Poza zakresem

- Relay i operacje bulk (osobne taski, jeśli będą potrzebne).
- Klient GraphQL.

## Ryzyka i otwarte pytania

- Licencja i aktywność Sangrii oraz jej zgodność ze Scalą 3.9 LTS.
- Strumienie subskrypcji: Pekko `Source`, `fs2.Stream` czy `ZStream`; zależy od COILIX-00020 i kontraktu strumieni w COILIX-00023.
- Kod musi spełniać zasady z `CLAUDE.md`.
