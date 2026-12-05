# 0096: Taśma komend CQRS jako osobny moduł z ogólnym szkieletem

- Status: proponowana
- Data: 2026-12-05
- Task: COILIX-00051
- Zmienia: 0094 (szkielet mutacji CQRS i numery modułów GraphQL)

## Kontekst

ADR 0094 umieścił szkielet mutacji CQRS w module GraphQL: `InputResolver`, `execute` i `MutationPipeline` jako beany dobierane po typach. Pierwsza implementacja pokazała, że to za mało i za dużo naraz: proces komendy (walidacja, wczytanie, logika, zapis, efekty) jest ten sam dla każdej komendy i każdego wejścia (GraphQL, Kafka, harmonogram, kod), a w GraphQL mieszał się z budową schematu. Opiekun przeszedł z nami taśmę stanowisk 2026-12-05.

## Decyzja

- **Osobny moduł `36_cqrs`** na rdzeniu. Wejścia to adaptery: GraphQL woła `CommandBus`, Kafka w `37_cqrs_kafka`. GraphQL przesuwa się na `38_graphql` i `39_web_graphql`.
- **Framework zna tylko stan.** `Change[S]` z `before`/`after` (oba `Option`) i rodzajem `Created`/`Updated`/`Deleted`/`NoChange`, `Outcome[+S]` z samym `after`. Zdarzenia, komendy następcze, zaplanowane i reaktory należą do drugiej warstwy aplikacji, razem z jej własnym typem wyniku.
- **Rodzaje komend we frameworku** nad jednym rdzeniem: `Create` (z `onExist`), `Update`, `Delete`, `Upsert`. Gwarancję obecności stanu dają typy metod, a błędy `NotFound`/`AlreadyExists`/`Conflict` trafiają do typu błędu aplikacji przez `CommandErrors`.
- **Jedna taśma na typ bazowy stanu `B`**, komenda na konkretny `S <: B`; generyki (`K, B, S, O, E, RCtx`) ustala raz druga warstwa. Komenda dostaje tylko kontekst do odczytu.
- **Stała kolejność, stanowiska jako beany** (po pełnym typie, sprawdzane przy starcie): `StateLoader`, `AccessGuard`, `OutcomeEnricher`, `StateWriter`, `OutcomeEffects`. Punkty wpięcia samej komendy (klucz, walidator, walidacja kontekstowa) to jawne metody, bez adnotacji i bez szukania `given`. Wygodny zwrot wyniku przez konwersje zostaje.
- **Konflikt wersji** ponawia taśmę od wczytania według `RetryPolicy` z configu, nadpisywanej przez wejście i komendę.
- **Zapis i efekty nie są atomowe**; writer widzi cały wynik (outbox w aplikacji), nieobsłużony błąd efektów to rozróżnialne `effectsFailed`.
- **`CommandOrigin`** (principal, źródło, correlation, causation) jedzie z komendą, a konteksty buduje `CommandContextFactory` aplikacji.
- **`CommandBus` i rejestr komend** (`@Registered`), serializacja przez SPI `CommandCodec`.

## Konsekwencje

- Komenda to mała klasa z logiką; to samo zachowanie (walidacja, dostęp, ponowienia, metryki) ma każde wejście.
- Aplikacja pisze drugą warstwę raz: typ wyniku, konwersje, store, efekty, kontekst.
- Szkielet mutacji z ADR 0094 (`InputResolver`, `MutationPipeline`, reakcje poza frameworkiem) przestaje obowiązywać; GraphQL nad taśmą będzie projektowany od nowa w COILIX-00025.
- Opóźnione wykonanie (zaplanowane komendy, ponowienia efektów) to osobny ogólny mechanizm (COILIX-00053).

## Ustalenia z implementacji

- Reguły komendy to jawna metoda `violations: List[Violation]` (komenda woła w niej swój `Validator`), a nie pole `validator: Validator[Self]`.
- Metody komendy zwracają `Step[E, A]`. Konwersje z wartości, `IO` i `EitherIO` są w obiekcie towarzyszącym `Step`, więc kod aplikacji nie potrzebuje importu `scala.language.implicitConversions`; aplikacja dodaje własne konwersje (np. ze stanu do swojego wyniku) w obiekcie towarzyszącym swojego wyniku.
- Taśma jest beanem aplikacji typu `CommandLine[...]`, a szyna dostaje wszystkie taśmy jako `List[AnyCommandLine]` i wybiera je po klasie typu bazowego stanów.
- Rejestr `Commands` sprawdza przy starcie, że stany każdej komendy mają dokładnie jedną taśmę, przez nowy punkt `Registry.check` i błąd `RegistryError.RejectedElement` w `common`. Kontekst bez żadnej taśmy nie używa komend i nie jest sprawdzany, bo obiekty `@Registered` są widoczne na całym classpath (np. komendy bibliotek albo innych przykładów).
- Efekty działają także przy `NoChange` (zapis jest pomijany), bo wynik może nieść zdarzenia albo komendy następcze bez zmiany stanu.
- SPI `CommandCodec` przechodzi do COILIX-00052, gdzie pierwszy raz jest potrzebne.
