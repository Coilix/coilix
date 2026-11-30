# 0070: Procesory stanowe

- Status: proponowana
- Data: 2026-11-30
- Task: COILIX-00026 (krok 8)
- Rozwija: 0066 (grupy bez reshardingu), 0067–0069 (obsługa błędów elementów, współbieżność)

## Kontekst

Bulldozer ma `StatefulFlow`: stan per klucz w `StateStore`, krok zwracający nowy stan i wyniki, tick po stanach w pamięci i regułę „commit dopiero po utrwaleniu stanu”. Jego store na topiku ma niezaimplementowany bootstrap, więc po restarcie stan przepada po cichu. Szkic COILIX-00026 przewidywał `StatefulProcessor`, `Step`, `StateStore` dzielony po slotach, tick z retencją, ochronę epoką i kontrolę `slotCount` (kryteria 15 i 19). Po ADR 0066 shardy zmieniają się tylko z restartem całej grupy, więc ochrona epoką przed starym właścicielem nie jest potrzebna.

## Decyzja

- **`StatefulProcessor[A, K, S, R]`** rozszerza `ElementProcessor[A]`: `key`, `initial`, `step(state, element, context): IO[Step[S, R]]`, `emit(results, shard)`, `acknowledge`, `store(shard): IO[StateStore[K, S]]`, `tick`, `onTick(state, idle, TickContext)`, `retention` i `parallelism`.
- **Kolejność dla elementu**: odczyt stanu, krok (`Process`), zapis albo usunięcie (`State`), emisja (`Emit`), potwierdzenie (`Acknowledge`). Każdy etap idzie przez `ElementRecovery`; nowe etapy `FailureStage` to `State`, `Emit` i `Tick` i żaden z nich nie pozwala zgubić elementu. `Skip` kroku potwierdza element bez zmiany stanu.
- **`Step`** ma prywatny konstruktor i trzy konstruktory: `keep` (bez zapisu), `update(state, emit)` i `done(emit)` (usunięcie). Niespójnej kombinacji nie da się zbudować.
- **`StateStore[K, S]`** to SPI z `get`, `put`, `remove` i `entries` (`StoredState` z czasem zapisu dla ticka). Store otwiera się przy każdym starcie workera; błąd otwarcia zatrzymuje shard jako `Failed` (`ElementFailedException` z `halt`). Pominęliśmy `flush`, `evict`, `snapshot` i `bootstrap` ze szkicu: należą do store'ów trwałych (topik, baza), które przyjdą z konektorami.
- **`InMemoryStateStore`** jest domyślny: trzyma stany wszystkich slotów procesora (`Map[slot, Map[K, StoredState]]` w `Ref`) w leniwym polu procesora, więc przeżywa restarty workera, a widok sharda (`InMemoryShardStates`) widzi tylko sloty sharda; klucz trafia do slotu przez `ShardKeys.slotOf` jego tekstu. Store pamięta liczbę slotów z pierwszego otwarcia i odrzuca shard z inną.
- **Współbieżność**: elementy jednego klucza idą po kolei, do `parallelism` kluczy naraz (`Concurrency.perKey` z ADR 0069). **Tick** co `tick` wchodzi do tego samego strumienia (`mergeHaltL`) i bierze wszystkie pozwolenia semafora, więc działa, gdy żaden element nie jest przetwarzany. Retencja (`StateRetention.removable`) usuwa stan bez `onTick`; czas bezczynności liczy się od ostatniego zapisu.
- **Bez epoki**: nie ma `fence(epoch)`. Przy statycznych grupach (ADR 0066) dwie repliki obsługują ten sam slot tylko przez chwilę rolling update; store trwały, który tego potrzebuje, doda ochronę sam.

## Konsekwencje

- Utrwalenie przed potwierdzeniem daje at-least-once ze stanem: po błędzie krok może się powtórzyć, więc musi być idempotentny.
- Stan w pamięci ginie przy restarcie aplikacji; trwałość wymaga własnego `StateStore` (kompaktowany topik w `processing-kafka` to osobny krok konektora).
- Tick wstrzymuje elementy sharda na czas przejścia po stanach.
