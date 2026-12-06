# 0097: Uchwyty typów GraphQL na derywacji Sangrii

- Status: proponowana
- Data: 2026-12-06
- Task: COILIX-00025
- Rozwija: 0072 (hierarchia uchwytów), 0075 (uchwyty JSON)

## Kontekst

ADR 0072 przewidział uchwyty `InputObject`, `OutputObject` i `ValueObject` w module GraphQL, obok uchwytów JSON. Wcześniejszy projekt GraphQL z własnym modelem typów, kontraktami-traitami, szkieletem mutacji CQRS i schematem per użytkownik został wycofany. Aplikacja potrzebuje przede wszystkim prostego sposobu, żeby jej typy dostały typy GraphQL Sangrii bez ręcznego pisania instancji.

Derywacja Sangrii (`deriveObjectType`, `deriveInputObjectType`) szuka typów pól przez `GraphQLOutputTypeLookup` i `GraphQLInputTypeLookup`. Argumenty Sangrii potrzebują `FromInput`. W Scali 3 obiekt pakietu `sangria.schema` nie należy do zakresu niejawnego, więc wbudowane skalary są widoczne tylko po imporcie.

## Decyzja

- **Moduł `38_graphql`** jest modułem integracyjnym na `31_json`, w grupie wydań `json`, z Sangrią i `sangria-circe`.
- **Uchwyt na kierunek**: `OutputObject[A]` rozszerza `EncoderObject[A]` i `GraphQLOutputTypeLookup[A]`, a `InputObject[A]` rozszerza `DecoderObject[A]`, `GraphQLInputTypeLookup[A, A]` i `FromInput[A]`. `derives` kładzie uchwyt w companionie typu, więc derywacja Sangrii i argumenty znajdują go bez importów. Jeden uchwyt dla obu kierunków nie jest możliwy, bo oba lookupy Sangrii mają metodę `graphqlType` o różnych typach. Typ czytany i zwracany ma więc `derives InputObject, OutputObject` zamiast `ValueObject` z ADR 0072, a uchwyty GraphQL zastępują uchwyty JSON, bo same dają kodeki.
- **Wejście przez dekoder JSON**: `FromInput` buduje wejście jako JSON (`CirceResultMarshaller`) i czyta je dekoderem uchwytu. Nazwy pól, przypadków i enumów, kontrole typów wartości i komunikaty są więc te same co w JSON. Z tego powodu nie ma ustawień `deriveInputObjectType`: zmiana nazwy pola rozjechałaby się z dekoderem.
- **Typy biblioteki wprost**: case class i przypadki typu zamkniętego wyprowadza derywacja Sangrii, a `OutputObject.configured` przekazuje jej ustawienia. Typy, których sama nie znajdzie (skalary wbudowane, `ScalarAlias` typów wartości, `EnumType` enumów, lookup `EditOption`, `ToInput` wartości domyślnych), makro deklaruje jako lokalne `given` wokół jej wywołania. Pole typu z własnym uchwytem nie dostaje lokalnego `given`.
- **Odwzorowanie**: typ zamknięty to unia przypadków na wyjściu i obiekt `@oneOf` z polem na przypadek na wejściu, zgodny z kodowaniem `Wrapped` w JSON (wejście typu z `@Discriminator` się nie kompiluje). `EditOption` to opcjonalny obiekt `<Wewnętrzny>Edit` z polem `value`, jak `{"value": ...}` w JSON. Typy z `OutputObject` mają kontekst `Any`.
- **Pola czytające kontekst: `ContextObject[A, Ctx]`.** `derives` obsługuje tylko uchwyty z jednym parametrem typu, a makro wołane w traicie rodzica nie widzi ciała obiektu (jak w ADR 0093), więc companion rozszerza `ContextObject` i nadpisuje `objectType: ObjectLikeType[Ctx, A]`, zwykle przez `ContextObject.derived(ustawienia*)`, które wyprowadza `deriveObjectType[Ctx, A]` z tymi samymi lokalnymi `given`. Typy `A` i `Ctx` wynikają z typu nadpisywanej metody. Companion daje `GraphQLOutputTypeLookup[A]` i `ObjectLikeType[Ctx, A]`. Aplikacja ustala kontekst raz, we własnym traicie (`trait ShopObject[A] extends ContextObject[A, ShopContext]`).
- **Jeden kontekst**: Sangria nie sprawdza kontekstu typów pól (typ pola to `OutputType[_]`), a w zapytaniu daje każdemu polu ten sam kontekst. Makro przerywa więc kompilację, gdy pole (także w `Option` i kolekcji) ma `ContextObject` dla innego kontekstu niż typ wokół niego, a `OutputObject` liczy się jako kontekst `Any`.

## Konsekwencje

- Schemat buduje się z typów Sangrii i jej API, a uchwyty tylko oszczędzają pisania instancji. Endpoint, transport i wykonywanie zapytań zostają poza modułem.
- Opisu kształtu (`Shape`) GraphQL na razie nie czyta, więc typ z kształtem JSON potrzebuje osobnego typu dla GraphQL.
- Typy nazywa się nazwą klasy, więc dwie klasy o tej samej nazwie w różnych pakietach dają konflikt nazw w schemacie, który zgłasza Sangria przy budowie schematu.
