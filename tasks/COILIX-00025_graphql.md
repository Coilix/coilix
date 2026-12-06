# COILIX-00025: Uchwyty typów GraphQL na Sangrii (`graphql`)

## Cel

Typ aplikacji dostaje typy GraphQL Sangrii jednym uchwytem na kierunek, tak jak dostaje kodeki JSON: `derives OutputObject` daje typ wyjściowy, a `derives InputObject` typ wejściowy i odczyt argumentów. Typy powstają derywacją Sangrii, więc schemat składa się z typów samej Sangrii, bez własnego modelu pośredniego. Decyzje opisuje ADR 0097.

## Stan obecny

- `31_json` daje uchwyty `EncoderObject`, `DecoderObject`, `JsonObject` z kodekami `@ValueType`, enumów, `EditOption` i typów zamkniętych (ADR 0075, 0093).
- Wcześniejszy projekt GraphQL (schemat per użytkownik, kontrakty-traity, szkielet mutacji CQRS, transport, subskrypcje, batching) został wycofany razem z jego taskami. Moduł GraphQL nie istnieje.

## Zakres

1. **Moduł `38_graphql`** (moduł integracyjny na `31_json`, grupa wydań `json`; Sangria i `sangria-circe`).
2. **`OutputObject[A]`**: `EncoderObject[A]` i `GraphQLOutputTypeLookup[A]` Sangrii, więc `deriveObjectType` i pola deklarowane ręcznie znajdują typ bez importów. `OutputObject.configured(ustawienia*)` przekazuje ustawienia `deriveObjectType`.
3. **`InputObject[A]`**: `DecoderObject[A]`, `GraphQLInputTypeLookup[A, A]` i `FromInput[A]` Sangrii. Wejście buduje się jako JSON (`CirceResultMarshaller`) i czyta dekoderem typu, więc nazwy, kontrole i komunikaty są te same co w JSON.
4. **Odwzorowanie typów**: case class przez `deriveObjectType`/`deriveInputObjectType` (wejście jako `<Nazwa>Input`), `@ValueType` jako `ScalarAlias` skalara wartości wewnętrznej z kontrolą konstruktora, enum bez parametrów jako `EnumType` nazw z JSON, typ zamknięty jako unia przypadków (wyjście) i obiekt `@oneOf` z polem na przypadek (wejście), `EditOption` jako opcjonalny obiekt `<Wewnętrzny>Edit` z polem `value`, wartości domyślne pól jako domyślne wartości wejścia.
5. **`ContextObject[A, Ctx]`** dla typów z polami czytającymi kontekst zapytania: companion rozszerza trait i nadpisuje `objectType` (zwykle `ContextObject.derived(ustawienia*)`), aplikacja ustala kontekst raz we własnym traicie, a pole typu z innym kontekstem nie kompiluje się (także w `OutputObject`).
6. **Typy, których derywacja Sangrii nie znajdzie sama** (skalary wbudowane, typy wartości, enumy, zmiany, zapis wartości domyślnych), makro deklaruje jako lokalne `given` wokół wywołania derywacji Sangrii.
7. **Kontrole przy kompilacji**: pole typu bez uchwytu (z podpowiedzią uchwytu), `Map`, `Set` na wejściu, `EditOption` na wyjściu, przypadek bez pól, wejście typu z `@Discriminator`, `configured` i `ContextObject.derived` na typie innym niż case class, pole z innym kontekstem.
8. Demo (`ServiceJobsGraph` z kontekstem `ServiceShift`: zapytania o otwarte zlecenia z polem `sameVehicle` i podgląd zmiany notatek), przewodnik EN/PL `guides/graphql` z przykładami, changelog grupy `json`.

## Kryteria akceptacji

- `derives InputObject, OutputObject` na case class, typie wartości, enumie i typie zamkniętym daje typy, które renderują się w schemacie Sangrii i działają w zapytaniu: wyjście zwraca pola, wejście czyta argumenty dekoderem, a zła wartość typu wartości odrzuca zapytanie z komunikatem konstruktora.
- Uchwyty dają też kodeki JSON typu.
- Typ odwołujący się do siebie i typ z `configured` działają.
- Pola `ContextObject` czytają kontekst zapytania, także w zagnieżdżonych typach.
- Błędne przypadki z punktu 7 nie kompilują się, z komunikatem wskazującym pole.

## Poza zakresem

- Zapytania i mutacje z adnotacji nad metodami (COILIX-00054), endpoint HTTP GraphQL, transport, GraphiQL i klient testowy.
- Opis kształtu (`Shape`) dla GraphQL i ustawienia `deriveInputObjectType` (nazwy wejścia muszą się zgadzać z JSON).

## Ryzyka i otwarte pytania

- Makro polega na tym, że derywacja Sangrii widzi lokalne `given` w miejscu rozwinięcia; zmiana tego w Sangrii albo w kompilatorze wyjdzie w testach modułu.
