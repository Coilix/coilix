# COILIX-00025: GraphQL na Sangrii (`graphql`, `web-graphql`)

## Cel

Aplikacja wystawia API GraphQL nad modułem HTTP. Typy GraphQL powstają z tego samego opisu typu co kodeki JSON (`Shape`, ADR 0093), więc pole usunięte z JSON-a nie pojawia się w schemacie. Operacje deklaruje się dwiema drogami: prostym kontraktem-traitem albo klasami CQRS na ogólnym szkielecie, na którym aplikacja buduje własną warstwę. Każdy użytkownik widzi wariant schematu zawierający tylko to, do czego ma dostęp. Decyzje opisuje ADR 0094.

## Stan obecny

- `21_web` (http4s, Ember) wystawia endpointy z kontraktu-traitu, ma filtry, CORS, domyślną odmowę i `WebTestClient` (ADR 0074).
- `Shape` w `common` i `ShapeReader` czytany makrem (ADR 0093) są gotowe do użycia przez drugi format; typy zamknięte opisują `@Discriminator` i `@TypeName`.
- `11_security` daje `Principal`, `AccessPolicy` z domyślną odmową i adnotacje czytane makrem; `12_i18n` daje `Translator`, `13_metrics` metryki na OpenTelemetry.
- Moduł GraphQL nie istnieje.

## Zmiana po projekcie taśmy CQRS (2026-12-05)

Proces komendy przechodzi do osobnego modułu `36_cqrs` (COILIX-00051, ADR 0096), więc ten task trzeba przeprojektować przed implementacją:

- szkielet mutacji CQRS z punktu 5 (`InputResolver`, `execute`, `MutationPipeline`) znika: mutacja CQRS woła `CommandBus.send`, a odpowiedź rzutuje jawna metoda drugiej warstwy z `Processed[K, S, O]`;
- walidacja wejścia, sprawdzenie dostępu do danych i reakcje na zapis należą do taśmy i drugiej warstwy aplikacji, nie do GraphQL;
- `GraphQLContextFactory` buduje `CommandOrigin` dla taśmy obok kontekstów zapytań;
- typy GraphQL to typy Sangrii wprost, bez własnego modelu pośredniego, pełne generyki bez `Any`, mało makr;
- moduły przesuwają się na `38_graphql` i `39_web_graphql`; czy droga CQRS jest w `38_graphql` (zależność od `cqrs`), czy w osobnym module integracyjnym, ustalamy przy przeprojektowaniu.

Transport (punkt 10), testkit (11), błędy (7), limity (8), metryki (9) i `BatchLoader` zostają bez zmian.

## Zakres

Całość w jednym PR, w tej kolejności:

1. **Moduł `38_graphql`** (tylko na rdzeniu: `common`, `concurrency`, `security`, `i18n`, `metrics`; Sangria i `sangria-circe`, bez `31_json`):
   - uchwyty `InputObject`, `OutputObject`, `ValueObject` z `derives` i `shaped(Shape[A]...)`, makro budujące typy Sangrii z planu typu i `Shape`;
   - skalary: każdy `@ValueType` jako nazwany skalar, gotowe skalary `Instant`, `OffsetDateTime`, `LocalDate`, `Duration` (także `FiniteDuration`, ISO-8601), `BigDecimal` i `Long` jako tekst, `UUID`, `Json`; własne przez `given GraphQLScalar[A]`;
   - enumy, `EditOption` w inputach (brak pola → `NoEdit`, `null` → `SetTo(None)`, wartość → `SetTo(Some(v))`);
   - typy zamknięte: na wyjściu interface, gdy trait deklaruje wspólne abstrakcyjne pola, w przeciwnym razie union; na wejściu input object `@oneOf` z polem na każdy przypadek; nazwy przypadków z `@TypeName`, domyślnie nazwa klasy.
2. **Wykonanie**: własny `AsyncExecutionScheme` przez `Dispatcher` runtime aplikacji (nie globalny runtime), resolvery w `IO`; `BatchLoader[K, V]` jako bean (`one`, `optional`, `many`, cache na żądanie) nad `DeferredResolver`.
3. **Kontekst**: `GraphQLRequestContext` (Principal, żądanie, `Accept-Language`, `SchemaKey`, loadery żądania) i bean `GraphQLContextFactory[Ctx, ReadCtx]`, który buduje z niego pełny i okrojony kontekst aplikacji.
4. **Droga traitowa**: kontrakt-trait z `@Query`/`@Mutation` jak w `HttpEndpoints`, bean implementuje; query dostaje tylko okrojony kontekst.
5. **Szkielet CQRS**:
   - mutacja w trzech krokach: `InputResolver[M, I, E]` (`Self → I`, pełny kontekst, tylko odczyt), `execute(input)(using ReadCtx): EitherIO[E, O]`, `MutationPipeline[O, R, E]` (`run(o)(using Ctx): EitherIO[E, R]`, zapis i publikacja; `R` z `OutputObject`, domyślny pipeline zwraca `O`);
   - query jako jeden trait `CqrsQuery[Self, O, ReadCtx]`, krotność wyniku z `given QueryCardinality[O]` (`A`, `Option[A]`, `Seq[A]` wbudowane), opcjonalny `InputResolver`;
   - resolvery i pipeline'y to beany dobierane po typach, konkretna operacja może wskazać własne;
   - operacje odkrywane adnotacją (`@CqrsQuery`, `@CqrsMutation`), ustawienia przez `derives` albo obiekt ustawień (`MutationSettings[M]`, `QuerySettings[Q]`);
   - automatyczna walidacja wejścia przed resolverem, gdy dla typu wejścia istnieje walidator.
6. **Schemat filtrowany per użytkownik**: `SchemaKey` i `SchemaFilter` od aplikacji, domyślny filtr z adnotacji przez `AccessPolicy` (domyślna odmowa), cache wariantów. Filtr ukrywa operacje, pola wyjściowe i wejściowe, argumenty i wartości enumów; ukrycie wymaganego wejścia to błąd budowy wariantu, typy puste lub nieosiągalne znikają. `FieldGenerator[D]` i `TypeEnricher` dokładają operacje i pola, wszystko przez filtr.
7. **Błędy**: `GraphQLErrorMapper[E]` (given albo bean), gotowe mapowania dla `Message`, naruszeń walidacji i `FORBIDDEN`; `message` tłumaczony według `Accept-Language`, `extensions.code` z parametrami; nieprzewidziany błąd to `INTERNAL` z identyfikatorem korelacji, szczegóły tylko z `coilix.graphql.expose-internal-errors`.
8. **Limity**: `coilix.graphql.max-depth = 15`, `max-complexity = 1000` (koszt pola domyślnie 1, lista mnoży, własny koszt w metadanych pola), `timeout = 30s`; kody `QUERY_TOO_DEEP`, `QUERY_TOO_COMPLEX`, `TIMEOUT`. Introspekcja włączona (`coilix.graphql.introspection.enabled`), pokazuje wariant użytkownika.
9. **Metryki**: liczba i czas operacji według nazwy, błędy według `code`.
10. **Moduł `39_web_graphql`** (`web` + `graphql`): endpoint POST i GET (GET tylko dla query, mutacja przez GET → 405) pod `coilix.graphql.path` (domyślnie `/graphql`), kody HTTP według GraphQL over HTTP (200 po wykonaniu, 400 przy błędzie parsowania lub walidacji), `Principal` z pipeline'u `web`, CORS z filtrów `web`, GraphiQL pod `/graphiql` przy `coilix.graphql.graphiql.enabled` (domyślnie wyłączony).
11. **Testkit**: `GraphQLTestClient` na `WebTestClient`: `query[A](text, variables)` zwraca `GraphQLResult[A]` (rozróżnia `data` i `errors`, `errorCodes`), `as(principal)`, `run(operacja)` z dokumentem generowanym z pól widocznych w wariancie użytkownika.
12. Przewodnik w obu językach, changelog grup `graphql` i `web-graphql`, wpisy w `overview.md` dla komponentów z `ConfigPath`.

## Proponowany projekt

```scala
case class AppCtx(req: GraphQLRequestContext, repo: Repo, publisher: Publisher)
case class AppReadCtx(req: GraphQLRequestContext, reader: RepoReader)

@CqrsMutation
case class CloseOrder(id: OrderId, note: EditOption[String] = NoEdit) derives MutationSettings
object CloseOrder extends AppMutation[CloseOrder, Order] {
  def execute(order: Order)(using AppReadCtx): EitherIO[AppError, Order] = ...
}

@CqrsQuery
case class OrderById(id: OrderId) derives QuerySettings
object OrderById extends AppQuery[OrderById, Option[OrderView]] {
  def execute(q: OrderById)(using AppReadCtx): EitherIO[AppError, Option[OrderView]] = ...
}
```

`AppMutation` i `AppQuery` to druga warstwa w aplikacji: ustala typy kontekstu, błędu i domyślnych resolverów (np. wczytanie encji po `id`) oraz pipeline'u (np. zapis i koperta odpowiedzi ze zdarzeniami). W Scali 3 nie ma projekcji typu `Ent#ID`, więc druga warstwa wiąże typy przez type member z doprecyzowaniem albo jawny parametr typu.

## Kryteria akceptacji

1. Typ z `OutputObject`/`InputObject` ma w schemacie te same pola co w JSON przy tym samym `Shape`; błędny selektor jest błędem kompilacji.
2. Query i mutacja działają obiema drogami; query nie ma dostępu do pełnego kontekstu (sprawdza kompilator).
3. Dwóch użytkowników z różnymi uprawnieniami dostaje różne warianty schematu, a pole spoza wariantu to błąd walidacji zapytania.
4. `BatchLoader` łączy wywołania z jednego poziomu zapytania w jedno ładowanie (test z licznikiem).
5. Błędy mają przetłumaczony `message` i `extensions.code`; nieprzewidziany wyjątek nie ujawnia szczegółów bez flagi.
6. Limity głębokości, złożoności i czasu odrzucają zapytanie z kodem.
7. `sbt testFull doc` przechodzi, moduły mają testy działania bez innych funkcji na classpath.

## Poza zakresem

- Demo GraphQL: osobny task COILIX-00046 po skończeniu całej serii GraphQL (wyjątek od reguły „demo w tym samym PR” tylko dla GraphQL). Tutaj tylko testy modułów.
- Subskrypcje: w drodze traitowej nie będzie ich wcale; `CqrsSubscription` to COILIX-00045. Szkielet z tego taska ma pozwolić dodać je bez zmian (wspólne metadane, filtr, resolver).
- Mutacje zbiorcze: to zwykła mutacja zapisująca encję zlecenia zbiorczego, w warstwie aplikacji.
- Relay i paginacja: razem z dynamicznymi zapytaniami warstwy danych (COILIX-00049).
- Reaktory, zaplanowane komendy, generator identyfikatorów, zachowanie przy istniejącej encji: kod resolverów i pipeline'ów aplikacji.
- Batching zapytań i persisted queries: COILIX-00048.
- Klient GraphQL: COILIX-00047.
- „Errors as data” (unie błędów w wyniku): ewentualnie później.

## Ryzyka i otwarte pytania

- `sangria-cats-effect-experimental` jest eksperymentalny; opakowujemy go w typy Coilix, żeby wymiana nie zmieniała API.
- Wsparcie `@oneOf` w Sangrii 4: w razie braku własna walidacja „dokładnie jedno pole”.
- Odkrywanie klas `@CqrsQuery`/`@CqrsMutation`: adnotacje Scali nie są widoczne dla skanera classpath, więc odkrywanie musi pójść przez beany (obiekt operacji jako komponent) albo adnotację runtime w module Java; do rozstrzygnięcia przy implementacji.
- Zgodność Sangrii ze Scalą LTS i licencja (Apache-2.0) do potwierdzenia `checkLicenses`.
