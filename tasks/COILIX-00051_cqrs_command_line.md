# COILIX-00051: Taśma komend CQRS (`cqrs`)

## Cel

Każda komenda zmieniająca stan przechodzi przez tę samą taśmę stanowisk, tak jak samochód przez linię montażową: walidacja, klucz, wczytanie stanu, sprawdzenie dostępu, logika komendy, rodzaj zmiany, wzbogacenie wyniku, zapis, efekty, wynik. Komenda pisze tylko swoją logikę. Framework daje ogólny szkielet z parametrami typów, a aplikacja buduje nad nim drugą warstwę: swój typ stanu, wyniku, błędu i kontekstów oraz beany stanowisk (store, efekty). Na taśmie stanie później GraphQL (COILIX-00025) i wejście z Kafki (COILIX-00052).

## Stan obecny

- ADR 0094 przewidywał szkielet mutacji CQRS w samym GraphQL (`InputResolver`, `execute`, `MutationPipeline`), z reakcjami i zaplanowanymi komendami po stronie aplikacji. Pierwsza implementacja GraphQL (2026-12-04) została odrzucona, a szkielet przechodzi do osobnego modułu (ADR 0096).
- Rejestry `@Registered` są gotowe (ADR 0095), kontener szuka beanów po pełnym typie generycznym (`TypeInfo`), są `Validator`, `AccessPolicy`, `Metrics` i katalogi komunikatów.

## Zakres

1. **Moduł `36_cqrs`** (moduł funkcji, tylko na rdzeniu: `common`, `context`, `security`, `i18n`, `metrics`, `concurrency`). Kafka i GraphQL to adaptery w innych modułach.
2. **Model zmiany:**
   - `Change[S]` z `before: Option[S]`, `after: Option[S]` i `kind: ChangeKind` (`Created`, `Updated`, `Deleted`, `NoChange`; `None → None` to `NoChange`);
   - równość stanów przez bean `StateEquivalence[S]`, domyślnie `==` (aplikacja może pominąć np. metadane);
   - `trait Outcome[+S] { def after: Option[S] }`: framework zna tylko nowy stan. Zdarzenia, komendy następcze i zaplanowane definiuje druga warstwa we własnym typie wyniku.
3. **Rdzeń komendy i rodzaje** (parametry: klucz `K`, typ bazowy stanu taśmy `B`, konkretny stan `S <: B`, wynik `O[+X] <: Outcome[X]`, błąd `E`, kontekst tylko do odczytu `RCtx`):
   - `CqrsCommand` z `compute(before: Option[S])(using RCtx): EitherIO[E, O[S]]`, `key(using RCtx): EitherIO[E, K]`, `validator: Validator[Self]` (domyślnie pusty) i `validate(using RCtx): EitherIO[E, Unit]` (domyślnie sukces);
   - gotowe rodzaje, które same implementują `compute`: `CreateCommand` (`create`, `onExist`: `Abort` / `UpdateIfExist` z `update(existing)` / `Replace`), `UpdateCommand` (`update(existing: S)`, brak stanu → `NotFound`), `DeleteCommand` (`delete(existing: S)`, brak stanu → `NoChange` albo `NotFound` według ustawienia komendy), `UpsertCommand` (`compute` wprost);
   - zawężenie `B` do `S` przez `TypeTest[B, S]`; stan innego typu pod tym kluczem → `NotFound`;
   - konwersje dla wygodnego zwrotu: logika komendy może zwrócić `O[S]`, `IO[O[S]]` albo `EitherIO[E, O[S]]`. Konwersję ze stanu `S` do `O[S]` i metody rozszerzające budowniczego wyniku daje druga warstwa.
4. **Błędy taśmy** przez given `CommandErrors[K, E]`: `invalid(violations)`, `notFound(key)`, `alreadyExists(key)`, `conflict(key)`, `effectsFailed(key, cause)`. Komunikaty w katalogu `CqrsMessages`.
5. **Stanowiska jako beany kontenera** (typowane na `B`, nie `S`, więc jeden komplet obsługuje wszystkie typy stanu taśmy):
   - `StateLoader[K, B, E]`: `load(key): EitherIO[E, Option[Loaded[B]]]`, `Loaded` niesie stan i opcjonalną wersję;
   - `AccessGuard[K, B, E, RCtx]`: `check(command, key, before, origin)`, wołany po wczytaniu, przed regułami rodzaju; domyślnie przepuszcza. Logikę (np. „czy użytkownik widzi X”) pisze aplikacja;
   - `OutcomeEnricher[K, B, O, E, RCtx]`: `enrich(change, o)`, przed zapisem, bez zapisu (tu aplikacja może np. odpalić swoje reaktory); domyślnie tożsamość;
   - `StateWriter[K, B, O, E]`: `write(key, change, o, expected: Option[Version])` z błędem `Conflict` albo `Failed`; strategię usuwania (fizycznie albo przez oznaczenie) wybiera implementacja aplikacji, a jej loader traktuje oznaczony stan jako brak;
   - `OutcomeEffects[K, B, O, E, Ctx]`: `apply(change, o)` po zapisie i `recover(change, o, error)`, domyślnie przekazuje błąd dalej. Kolejność efektów (zdarzenia, następcze, zaplanowane) ustala aplikacja w jednym beanie.
6. **Kolejność taśmy:** `validator` (wszystkie naruszenia naraz) → `validate` → `key` → `StateLoader` → `AccessGuard` → reguły rodzaju komendy → logika komendy → `Change` → `OutcomeEnricher` → `StateWriter` → `OutcomeEffects` → `Processed[K, S, O]` (klucz, `Change[S]`, wynik). Na odpowiedź API rzutuje wejście, nie taśma.
7. **Konflikt wersji:** ponowienie od wczytania stanu. `RetryPolicy` z `coilix.cqrs.conflict-retry` (domyślnie 3 próby, odstęp 10–50 ms z losowaniem, łącznie najwyżej 500 ms), nadpisywana przez wejście (`send(cmd, origin, policy)`) i przez komendę (`conflictRetry`). Przed zapisem nic nie ma efektów, więc ponowienie jest bezpieczne.
8. **Spójność:** zapis i efekty nie są atomowe. Writer widzi cały wynik, więc aplikacja może trzymać oczekujące efekty w tym samym dokumencie (outbox). Błąd efektów, którego aplikacja nie obsłużyła w `recover`, to `effectsFailed` z informacją, że stan jest zapisany.
9. **Pochodzenie i konteksty:** `CommandOrigin` (principal, źródło: `code` / `graphql` / `kafka` / `scheduled` / `follow-up`, `correlationId`, `causationId`). Bean aplikacji `CommandContextFactory[Ctx, RCtx]` buduje konteksty z pochodzenia jako `ResourceIO`. Komenda następcza dziedziczy `correlationId`, a `causationId` wskazuje rodzica.
10. **`CommandLine` i `CommandBus`:**
    - aplikacja jawnie deklaruje bean `CommandLine[K, B, O, E, Ctx, RCtx]` (case class z beanami stanowisk);
    - komendy to klasy z obiektem towarzyszącym `@Registered` w rejestrze `Commands`, z nazwą do serializacji;
    - `CommandBus.send(cmd, origin, policy)` kieruje komendę do taśmy jej typu `B`;
    - start aplikacji sprawdza, że każda zarejestrowana komenda ma taśmę z kompletem beanów (`StartupError`);
    - serializacja komendy i pochodzenia (nazwa + treść) przez SPI `CommandCodec`, bo moduł funkcji nie może zależeć od `31_json`; domyślny format do ustalenia w implementacji (protobuf z `common` albo JSON w module integracyjnym).
11. **Metryki** (OpenTelemetry): liczba i czas komend według nazwy i wyniku (ok, kod błędu, konflikt), liczba ponowień, błędy efektów.
12. **Demo** (w tym samym PR): druga warstwa warsztatu z magazynem w pamięci (z wersją), wszystkie cztery rodzaje komend i `onExist`, własny wynik ze zdarzeniami i konwersją ze stanu, enricher, efekty z komendą następczą przez `CommandBus`, `AccessGuard`, konflikt z ponowieniem, testy demo.
13. Testy, przewodnik w obu językach z przykładem w `99_docs`, changelog nowej grupy `cqrs`, wpisy w `overview.md`, `CLAUDE.md` (tabela modułów).

## Proponowany projekt

```scala
// druga warstwa aplikacji
case class AppOutcome[+S](after: Option[S], events: List[AppEvent], followUps: List[AnyCommand]) extends Outcome[S]

abstract class AppUpdate[S <: Entity](using TypeTest[Entity, S])
    extends UpdateCommand[EntityId, Entity, S, AppOutcome, AppError, AppReadCtx]

// komenda
case class MoveVehicle(id: VehicleId, bay: BayId) extends AppUpdate[Vehicle] {
  def update(vehicle: Vehicle)(using AppReadCtx) = vehicle.copy(bay = bay).emit(VehicleMoved(id, bay))
}

@Registered
object MoveVehicle extends CommandType[MoveVehicle]

// wywołanie
commandBus.send(MoveVehicle(id, bay), origin)
```

## Kryteria akceptacji

1. Komenda każdego rodzaju przechodzi pełną taśmę w ustalonej kolejności, a jej klasa zawiera tylko logikę i jawne metody (klucz, walidator).
2. `Update` bez stanu daje `NotFound`, `Create` z istniejącym stanem działa według `onExist`, `Delete` daje `Deleted`, a `None → None` daje `NoChange` bez zapisu.
3. Konflikt wersji ponawia taśmę od wczytania i kończy się `conflict` po wyczerpaniu polityki; wejście i komenda mogą nadpisać politykę.
4. `AccessGuard` odrzuca komendę przed logiką komendy, także przy ponowieniu.
5. Błąd efektów obsłużony w `recover` nie psuje wyniku; nieobsłużony daje `effectsFailed`.
6. Brak beana stanowiska dla zarejestrowanej komendy zatrzymuje start z listą braków.
7. `sbt testFull doc`, `checkFormat`, `checkLicenses` i `demo/run` przechodzą.

## Poza zakresem

- Wejście z Kafki i wysyłka komend następczych przez Kafkę: COILIX-00052.
- Opóźnione wykonanie (komendy zaplanowane, ponowienia efektów): COILIX-00053.
- Reaktory, zdarzenia domenowe, outbox i polityka principala komend następczych: druga warstwa aplikacji.
- GraphQL nad taśmą: COILIX-00025 (do przepisania po tym tasku).

## Ryzyka i otwarte pytania

- Parametrów typów jest sporo (`K, B, S, O, E, RCtx`, plus `Ctx` w taśmie); widać je tylko w drugiej warstwie, ale komunikaty kompilatora przy złym spięciu mogą być długie.
- Wyszukiwanie beanów po typie z parametrem wyższego rzędu (`O`) w `TypeInfo` do sprawdzenia na początku implementacji.
- Format domyślnego `CommandCodec`.

## Ustalenia z implementacji

- Reguły komendy to jawna metoda `violations: List[Violation]` (komenda woła w niej swój `Validator`), a nie pole `validator: Validator[Self]`.
- Metody komendy zwracają `Step[E, A]`. Konwersje z wartości, `IO` i `EitherIO` są w obiekcie towarzyszącym `Step`, więc kod aplikacji nie potrzebuje importu `scala.language.implicitConversions`; aplikacja dodaje własne konwersje (np. ze stanu do swojego wyniku) w obiekcie towarzyszącym swojego wyniku.
- Taśma jest beanem aplikacji typu `CommandLine[...]`, a szyna dostaje wszystkie taśmy jako `List[AnyCommandLine]` i wybiera je po klasie typu bazowego stanów.
- Rejestr `Commands` sprawdza przy starcie, że stany każdej komendy mają dokładnie jedną taśmę, przez nowy punkt `Registry.check` i błąd `RegistryError.RejectedElement` w `common`. Kontekst bez żadnej taśmy nie używa komend i nie jest sprawdzany, bo obiekty `@Registered` są widoczne na całym classpath (np. komendy bibliotek albo innych przykładów).
- Efekty działają także przy `NoChange` (zapis jest pomijany), bo wynik może nieść zdarzenia albo komendy następcze bez zmiany stanu.
- SPI `CommandCodec` przechodzi do COILIX-00052, gdzie pierwszy raz jest potrzebne.
