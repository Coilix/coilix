# 0079: Grupy i realmy w kliencie Admin API oraz alias `EitherIO`

- Status: proponowana
- Data: 2026-12-02
- Task: COILIX-00042 (krok 3)
- Rozwija: 0078 (klient Admin API Keycloaka), 0050 (błędy typowane w `EitherT`)

## Kontekst

Krok 2 COILIX-00042 dał klienta Admin API z użytkownikami i rolami. Krok 3 kończy obszary podstawowe: grupy i realmy. API Coilix zwraca przewidywalne błędy jako `EitherT[IO, E, A]` (ADR 0050), a pełny typ powtarza się w każdej sygnaturze serwisów; opiekun poprosił o alias jak `ResourceIO`.

## Decyzja

- **`EitherIO[E, A]`** w `01_common` jako alias `EitherT[IO, E, A]`, z obiektem `EitherIO` (`right`, `left`, `fromEither`, `fromOption`, `liftF`, `apply`), żeby nie podawać `IO` przy budowaniu wartości. To ten sam typ, więc zmiana jest zgodna wstecz; sygnatury w całym repozytorium (rdzeń, `web`, `processing`, `keycloak`, `keycloak-admin`, demo, przykłady i przewodniki) przechodzą na alias.
- **`GroupsApi`**: lista grup najwyższego poziomu z `GroupQuery` (także `q` atrybutów, `populateHierarchy`, `subGroupsCount`), licznik z obiektu `{"count": n}`, tworzenie z id z `Location`, podgrupy, przeniesienie istniejącej grupy (`POST .../children` z samym `id`), członkowie, mapowania ról przez `RoleMappingsApi` (tak jak użytkownicy) i uprawnienia zarządzania. `byPath` dzieli ścieżkę grupy na segmenty, bo Keycloak oczekuje `/group-by-path/staff/parts`, a nie zakodowanego `%2F`.
- **Realmy**: `RealmsApi` (lista, tworzenie) z klienta i `RealmApi` (odczyt, zmiana, usunięcie, zdarzenia i zdarzenia admina z `EventQuery`/`AdminEventQuery`, wielowartościowe parametry jako powtórzone klucze, konfiguracja zdarzeń, grupy domyślne, klucze, wylogowanie wszystkich).
- **Model realmu** `Realm` (odczyt) i `RealmChange` (zmiana i ustawienia nowego realmu) generowane ze specyfikacji OpenAPI Keycloaka 26.8.2: same ustawienia, wszystkie pola `Option`, bez kolekcji eksportu (użytkownicy, klienci, przepływy, dostawcy, komponenty; mają lub dostaną własne serwisy), bez pól przestarzałych i bez `localizationTexts`. Czasy zostają w sekundach jak w API.
- **Uprawnienia zarządzania** (`ManagementPermissions`) dla użytkowników realmu, grup i ról.

## Konsekwencje

- Zostają kroki 4–5: klienci i zakresy, mappery protokołów, dostawcy tożsamości, przepływy uwierzytelniania, komponenty, profil użytkownika, wykrywanie ataków, informacje o serwerze.
- Kod aplikacji pisze `EitherIO[E, A]` i `EitherIO.right(...)`; `EitherT` zostaje dostępne tam, gdzie potrzeba jego metod.
