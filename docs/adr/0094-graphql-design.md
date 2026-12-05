# 0094: Projekt GraphQL: Sangria, dwie drogi deklaracji, szkielet CQRS i schemat per użytkownik

- Status: proponowana
- Data: 2026-12-03
- Task: COILIX-00025
- Rozwija: 0072 (uchwyty GraphQL), 0093 (`Shape`)
- Częściowo zmieniona przez: 0096 (szkielet mutacji CQRS przechodzi do modułu `cqrs`, moduły GraphQL to `38_graphql` i `39_web_graphql`)

## Kontekst

ADR 0072 przewidział uchwyty `InputObject`, `OutputObject` i `ValueObject` w module GraphQL oraz GraphQL jako zwykły endpoint na `web`. Aplikacje, które przejdą na Coilix, mają wiele operacji o powtarzalnej budowie (wczytanie encji, logika, zapis, publikacja), różne zestawy uprawnień użytkowników i zapytania z zagnieżdżonymi relacjami. Potrzebują też prostych operacji bez tej ceremonii. Opiekun przeszedł z nami projekt 2026-12-03.

## Decyzja

### Silnik i typy

- **Sangria.** Typy GraphQL generuje makro z planu typu i `Shape` (ten sam `ShapeReader` co w JSON). Resolvery zwracają `IO`. Wykonanie idzie przez własny `AsyncExecutionScheme`, który oddaje `IO` do `Dispatcher` runtime aplikacji, nie do globalnego runtime'u; moduł `sangria-cats-effect-experimental` jest opakowany w typy Coilix.
- **Skalary:** każdy `@ValueType` jest nazwanym skalarem. Framework daje skalary czasu (ISO-8601), `BigDecimal` i `Long` jako tekst (bez utraty precyzji w JavaScripcie), `UUID` i `Json`; własne przez `given GraphQLScalar[A]`.
- **Typy zamknięte:** na wyjściu interface, gdy trait deklaruje wspólne abstrakcyjne pola, w przeciwnym razie union; na wejściu input object `@oneOf`. Nazwy przypadków z `@TypeName`. Formy JSON z dyskryminatorem nie przenoszą się do GraphQL, który rozróżnia przypadki przez `__typename`.
- **`EditOption`:** brak pola, jawne `null` i wartość dają trzy stany, tak jak w JSON.

### Deklaracja operacji

- **Dwie drogi, obie na adnotacjach:** kontrakt-trait z `@Query`/`@Mutation` (jak `HttpEndpoints`) oraz klasy CQRS (`@CqrsQuery`, `@CqrsMutation`) na ogólnym szkielecie. Framework daje tylko szkielet z parametrami typów; drugą warstwę (typy kontekstu, błędu, domyślne resolvery i pipeline'y) buduje aplikacja.
- **Dwa konteksty:** pełny i okrojony, bez zapisu. Ich kształt definiuje aplikacja; framework daje `GraphQLRequestContext` i bean `GraphQLContextFactory[Ctx, ReadCtx]`. Query obu dróg dostaje tylko okrojony kontekst, więc zapis w query blokuje kompilator.
- **Mutacja CQRS w trzech krokach:** `InputResolver` (`Self → I`, pełny kontekst, odczyt), `execute(input)(using ReadCtx): EitherIO[E, O]`, `MutationPipeline[O, R, E]` (zapis, publikacja, typ odpowiedzi `R`). Resolvery i pipeline'y to beany dobierane po typach. Framework nie narzuca koperty odpowiedzi ani modelu zdarzeń.
- **Query CQRS** to jeden trait; krotność wyniku wynika z `given QueryCardinality[O]`, więc nowe kształty wyników (np. strona wyników) dokłada się given-em, bez zmian szkieletu.
- **Walidacja wejścia** przed resolverem, gdy istnieje walidator typu. Reakcje na zapis, zaplanowane komendy, identyfikatory i operacje zbiorcze należą do aplikacji.
- **Subskrypcje** tylko w drodze CQRS, osobnym taskiem (COILIX-00045).

### Schemat i wykonanie

- **Wariant schematu per użytkownik z cache:** aplikacja definiuje `SchemaKey` i `SchemaFilter`; domyślny filtr czyta adnotacje przez `AccessPolicy` z domyślną odmową. Filtr ukrywa operacje, pola, argumenty i wartości enumów. Uprawnienia do danych (np. dzierżawca) sprawdza się dalej przy wykonaniu.
- **Generowanie:** `FieldGenerator[D]` (operacje z beanów typu `D`) i `TypeEnricher` (dodatkowe pola typów wyjściowych), oba przez filtr.
- **N+1:** `BatchLoader[K, V]` w `IO` jako bean, z cache na czas żądania.
- **Błędy:** `GraphQLErrorMapper[E]`, przetłumaczony `message`, `extensions.code`, nieprzewidziane błędy jako `INTERNAL` z identyfikatorem korelacji.
- **Limity** głębokości, złożoności i czasu z configu; introspekcja włączona domyślnie, bo pokazuje tylko wariant użytkownika.

### Moduły i transport

- **`36_graphql`** zależy tylko od rdzenia (oraz Sangrii i `sangria-circe`), więc działa bez HTTP. **`37_web_graphql`** łączy go z `web`: POST i GET (GET tylko dla query), kody HTTP według GraphQL over HTTP, GraphiQL na życzenie, klient testowy na `WebTestClient`.

## Konsekwencje

- Ten sam opis typu służy JSON-owi i GraphQL-owi; błędy opisu widać przy kompilacji.
- Aplikacja pisze drugą warstwę CQRS raz, a potem każda operacja to mała klasa z jedną metodą. Szkielet nie zależy od warstwy danych, więc warstwa danych i Elasticsearch mogą powstać później jako jedna z implementacji drugiej warstwy.
- Wariant schematu na użytkownika kosztuje budowę schematu przy pierwszym kluczu wariantu; cache ogranicza to do liczby różnych kluczy.
- Demo GraphQL powstaje osobnym taskiem po całej serii (COILIX-00046), wyjątkowo poza PR funkcji.
- Batching, persisted queries, klient GraphQL i Relay to osobne taski.
