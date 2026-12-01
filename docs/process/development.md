# Proces developmentu

Jak prowadzić zmiany od taska do wydania. Zasady kodu są w [CLAUDE.md](../../CLAUDE.md), standard wersji w [versioning.md](../architecture/versioning.md), a skrót dla kontrybutorów z zewnątrz w [CONTRIBUTING.md](../../CONTRIBUTING.md).

## Model gałęzi

Trunk-based development: jedna gałąź główna `master` i krótko żyjące gałęzie tematyczne. Nie ma gałęzi `develop`, a wydanie to tag na `master`.

| Gałąź | Skąd | Dokąd | Żyje | Do czego |
|---|---|---|---|---|
| `master` | | | zawsze | Zawsze kompiluje się i przechodzi testy. Każdy commit da się wydać. |
| `feature/COILIX-NNNNN-opis` | `master` | `master` przez PR | dni | Realizacja taska albo jego części. |
| `fix/COILIX-NNNNN-opis` | `master` albo `series/X.Y` | ta sama gałąź przez PR | godziny | Poprawka błędu. |
| `release/<grupa>-vX.Y.Z` | `master` albo `series/<grupa>-X.Y` | ta sama gałąź przez PR | do scalenia | Tylko zamknięcie changelogu wydania przed tagiem. |
| `series/<grupa>-X.Y` | tag `<grupa>-vX.Y.0` | nigdzie | do końca wsparcia linii | Poprawki `X.Y.Z+1` grupy po tym, jak `master` przeszedł na następną wersję. |

Zasady:

- `opis` to kilka słów w kebab-case po angielsku: `feature/COILIX-00004-bean-lifecycle`.
- Jedna gałąź to jeden task. Duży task można podzielić na kilka kolejnych gałęzi, ale każda zostawia `master` w stanie gotowym do wydania.
- Gałąź żyje krótko. Jeśli praca trwa dłużej niż tydzień, rebase na `master` co najmniej raz w tygodniu, żeby konflikty nie rosły.
- Funkcja, która nie jest gotowa, nie trafia na `master` w połowie. Albo czeka na gałęzi, albo jest dzielona na samodzielne kroki (najpierw trait i test, potem implementacja, potem podpięcie w `boot`).
- Gałęzi `series/<grupa>-X.Y` nie tworzy się na zapas, tylko wtedy, gdy trzeba wydać poprawkę starszej linii.

## Cykl życia taska

### 1. Przygotowanie

1. Task istnieje w `tasks/` według szablonu z [tasks/README.md](../../tasks/README.md). Nowy pomysł najpierw dostaje plik taska, potem kod.
2. Status w `tasks/README.md` zmienia się na „w toku”.
3. Gałąź od aktualnego `master`:

   ```sh
   git switch master
   git pull --rebase
   git switch -c feature/COILIX-NNNNN-opis
   ```

4. Do pracy nad dwiema rzeczami naraz zamiast przełączania gałęzi służy osobny katalog: `git worktree add ../coilix-NNNNN feature/COILIX-NNNNN-opis`.

### 2. Praca

- Jeden PR to jedna funkcja albo jedna poprawka. Wszystkie commity na gałęzi wnoszą albo poprawiają tę jedną rzecz. Inną zmianę (refaktoryzacja obok, aktualizacja narzędzi) robi się w osobnym PR.
- Commity według sekcji „Commity” w `CLAUDE.md`: angielski, prefiks z ID taska. Na gałęzi mogą być kroki pośrednie i poprawki po przeglądzie, bo PR jest scalany przez squash.
- Commity, PR-y, komentarze, issues, changelog i notki wydań nie zawierają informacji, że zmianę przygotowano z pomocą AI lub agenta: bez stopek `Co-Authored-By` z narzędziem AI, bez linii „Generated with …” i bez wzmianek o modelu.
- Każdy commit ma `Signed-off-by` (DCO): `git commit -s`. Żeby nie zapominać, wystarczy alias `git config alias.cs "commit -s"`.
- Nowe pliki od razu przez `git add`, przeniesienia przez `git mv`.
- W tym samym commicie co kod: testy munit, Scaladoc publicznego API, wpis w `changelog/<grupa>/unreleased.md` każdej zmienionej grupy wydań, jeśli zmiana jest widoczna dla użytkownika ([format](../../changelog/README.md)).

### 3. Sprawdzenie lokalne przed PR

```sh
sbt -Dsbt.server.autostart=false testFull doc "demo/run --coilix.cats-effect.exit-after-runners=true"
```

- `testFull` przechodzi (kompilacja z `-Werror`, warty wartremovera razem z własnymi z `tools/warts`, scalafmt).
- W logu `doc` nie ma `Couldn't resolve a member for the given link query`.
- `demo/run` startuje i pokazuje nową funkcję, jeśli task jej dotyczy. Samo demo działa do Ctrl+C jak serwer, więc w definicji ukończenia uruchamia się je z `--coilix.cats-effect.exit-after-runners=true`, które zamyka je po runnerach.

### 4. Pull request

1. Rebase na `master`, żeby historia była liniowa: `git fetch && git rebase origin/master`.
2. `git push -u origin feature/COILIX-NNNNN-opis` i PR do `master` (albo do `series/<grupa>-X.Y` dla poprawki starszej linii).
3. Tytuł PR: `COILIX-NNNNN: Opis`, po angielsku, w trybie rozkazującym. Po scaleniu staje się tytułem commita na `master` (GitHub dopisuje `(#N)`), więc opisuje całą funkcję, a nie ostatni krok. Opis PR: co się zmienia, jak to sprawdzić, czy zmiana jest **BREAKING**.
4. CI musi być zielone: formatowanie (scalafmt dla kodu i plików buildu, google-java-format dla Javy), testy na JDK 17 i 25, `doc`, audyt licencji, pokrycie testami (`testCoverage`), a po pierwszym wydaniu MiMa i TASTy-MiMa. PR, który zmienia tylko pliki niczytane przez build (np. `docs/`, `tasks/`), pomija kroki buildu, ale każdy job, który buduje, uruchamia wszystkie testy. Cache kompilacji pochodzi z ostatniego commita na `master`, pobrane zależności są w osobnym cache, a sbt jest uruchamiany ponownie tylko po błędzie pobierania (ADR 0023).
5. Przegląd według listy z sekcji [Przegląd](#przegląd).
6. Scalenie przez **Squash and merge** (jedyna włączona metoda, [ADR 0008](../adr/0008-squash-merge.md)). Na `master` trafia jeden commit na PR: tytuł z tytułu PR, treść z wiadomości commitów gałęzi, razem z ich `Signed-off-by`. Przed scaleniem warto przejrzeć proponowaną treść i usunąć z niej kroki pośrednie typu „fix typo”, zostawiając linie `Signed-off-by`.
7. Po scaleniu gałąź jest usuwana (GitHub robi to automatycznie przy ustawieniu „Automatically delete head branches”).

### 5. Zamknięcie taska

Status w `tasks/README.md` zmienia się na „zrobiony” w ostatnim PR taska. Task jest zrobiony, gdy spełnia kryteria akceptacji z pliku taska i definicję ukończenia niżej.

## Definicja ukończenia

- Kryteria akceptacji z pliku taska spełnione.
- `sbt testFull`, `sbt doc` (bez zepsutych linków) i `sbt demo/run` przechodzą.
- Każda nowa klasa ma testy, każdy publiczny element w `src/main` ma Scaladoc.
- Zmiana widoczna dla użytkownika ma opis w przewodniku po angielsku i po polsku ([zasady dokumentacji](documentation.md)). Obowiązuje od powstania przewodników w COILIX-00007.
- Wpis w `changelog/<grupa>/unreleased.md` z ID taska, z **BREAKING** i instrukcją migracji przy zmianie niezgodnej.
- `CLAUDE.md`, dokumenty w `docs/` (w tym tabela punktów rozszerzeń w `docs/architecture/overview.md`) i status w `tasks/README.md` zaktualizowane.
- Decyzja architektoniczna ma ADR w `docs/adr/`.
- Nowa zależność dopisana do [dependency-licenses.md](../legal/dependency-licenses.md) z licencją z listy dozwolonych.

## Przegląd

Projekt ma na razie jednego opiekuna, więc przegląd to samodzielne przejście listy w PR przed scaleniem. Gdy pojawią się kolejni opiekunowie, PR wymaga zatwierdzenia przez innego opiekuna.

- Czy zmiana zmienia publiczne API albo klucz configu? Jeśli tak, czy to jest odnotowane jako **BREAKING** i czy numer następnej wersji to uwzględnia?
- Czy usuwany element był najpierw oznaczony `@deprecated`?
- Czy żaden tekst, komunikat ani test nie jest skopiowany ani sparafrazowany ze Springa?
- Czy rdzeń (`common`, `annotations`, `config`, `context`, `boot`) nie zależy od modułów funkcji?
- Czy komunikaty błędów mówią użytkownikowi, co zrobić?

## Wydanie

Każda grupa wydań (`core` albo moduł funkcji) ma własne wersje i tagi `<grupa>-vX.Y.Z` ([versioning.md](../architecture/versioning.md)). Wydania wychodzą z `master` (linia bieżąca) albo z `series/<grupa>-X.Y` (starsza linia). W fazie `0.x` zmiana niezgodna podnosi `MINOR`, reszta `PATCH`. Moduł funkcji wychodzi tylko wtedy, gdy rdzeń nie zmienił się od ostatniego `core-v*`. W przeciwnym razie najpierw wychodzi rdzeń.

1. Upewnij się, że CI na gałęzi wydania jest zielone i że jesteś na aktualnym `master` (albo `series/<grupa>-X.Y`) bez lokalnych zmian.
2. Przygotuj PR wydania:

   ```sh
   cd 99_docs/website
   npm run prepare-release -- <grupa> X.Y.Z
   ```

   Skrypt (`scripts/prepare-release.mjs`) sprawdza gałąź, wersję względem tagów grupy, wpisy w `unreleased.md` i to, że moduł funkcji ma wydany rdzeń. Potem zakłada gałąź `release/<grupa>-vX.Y.Z`, zmienia nazwę `changelog/<grupa>/unreleased.md` na `X.Y.Z.md` z nagłówkiem (`version`, dzisiejsza `date`, dla modułu funkcji `requires-core` z ostatniego tagu `core-v*`), zakłada pusty `unreleased.md`, przy pierwszej wersji nowej linii grupy z przewodnikami (np. `core` `X.Y.0`) tworzy kopię przewodników i przykładów dla linii `X.Y` ([documentation.md](documentation.md#wersje), wymaga `npm ci`), commituje z `Signed-off-by` (`COILIX-00000: Release <grupa> X.Y.Z`), wypycha gałąź i otwiera PR przez `gh`. Z `--no-push` kończy na lokalnym commicie. Skrypt działa lokalnie, a nie jako workflow, bo PR otwarty domyślnym tokenem GitHub Actions nie uruchamia CI.
3. Popraw w PR treść wpisów, jeśli trzeba, i scal go przez „Squash and merge”.
4. Tag podpisany na commicie scalenia:

   ```sh
   git switch master && git pull --rebase
   git tag -s <grupa>-vX.Y.Z -m "Coilix <grupa> X.Y.Z"
   git push origin <grupa>-vX.Y.Z
   ```

5. Tag uruchamia `release.yml`:
   1. `scripts/release-tag.mjs` sprawdza nazwę tagu, to, że commit jest na `master` albo `series/<grupa>-X.Y`, że wersja jest nowsza od tagów grupy (na gałęzi linii: od tagów tej linii), plik `changelog/<grupa>/X.Y.Z.md` i dla modułu funkcji zgodność `requires-core` z ostatnim wydaniem rdzenia,
   2. `sbt "releaseVerify <grupa> X.Y.Z"` sprawdza, że grupa ma publikowane moduły z wersją z tagu, i uruchamia na nich `checkReleasedCore` (moduł funkcji), `checkLicenses`, `testFull` i `mimaReportBinaryIssues`,
   3. `sbt ci-release` z `RELEASE_GROUP=<grupa>` podpisuje i publikuje na Maven Central tylko moduły tej grupy,
   4. powstaje GitHub Release z treścią pliku changelogu,
   5. workflow „Publish docs” publikuje stronę z `master` i dla `core` dokumentację API linii z commitu tagu ([documentation.md](documentation.md#publikacja)).

   Każdy błąd w krokach 1–3 zatrzymuje wydanie przed publikacją. Gdy zawiedzie tylko publikacja strony, artefakty są już wydane: popraw przyczynę i uruchom „Publish docs” ręcznie z tym tagiem.
6. Sprawdź artefakty na Maven Central (pojawiają się po kilkunastu minutach), stronę GitHub Release i `docs.coilix.dev`.

Wydania przedpremierowe (`<grupa>-vX.Y.Z-M1`, `<grupa>-vX.Y.Z-RC1`) idą tą samą drogą. `-M` to kamień milowy bez gwarancji stabilności API, `-RC` to kandydat, w którym zmieniają się już tylko poprawki.

Moduł funkcji da się wydać dopiero po zdjęciu z niego `unpublished`.

## Utrzymanie starszej linii

Przykład: wydane jest `0.3.0`, `master` ma już zmiany niezgodne do `0.4.0`, a w `0.3.0` jest błąd.

1. Poprawka trafia najpierw na `master` przez zwykły PR (gałąź `fix/COILIX-NNNNN-opis`), o ile błąd tam występuje.
2. Gałąź linii, jeśli jeszcze nie istnieje: `git switch -c series/core-0.3 core-v0.3.0 && git push -u origin series/core-0.3`.
3. Przeniesienie poprawki: gałąź `fix/COILIX-NNNNN-opis-0.3` od `series/core-0.3`, `git cherry-pick -x <commit>`, PR do `series/core-0.3`.
4. Na `series/core-0.3`: plik `changelog/core/0.3.1.md` (jak w kroku 2 [wydania](#wydanie)), tag `core-v0.3.1` na tej gałęzi, push tagu.
5. Plik `changelog/core/0.3.1.md` trafia też na `master` przez PR, żeby wszystkie wydania były na stronie `/changelog`, która powstaje z `master`.

Wspierana jest tylko najnowsza linia `MINOR`. Starsze linie dostają poprawki bezpieczeństwa, jeśli opiekun tak zdecyduje, a decyzja trafia do `SECURITY.md`.

## Ochrona gałęzi na GitHubie

Repozytorium jest publiczne od 2026-11-02 i ma reguły (rulesets) zapisane w [`.github/rulesets/`](../../.github/rulesets). Po zmianie reguły w ustawieniach GitHuba aktualizuje się też plik JSON, a nowe repozytorium konfiguruje się przez `gh api -X POST repos/<org>/<repo>/rulesets --input <plik>`.

- `master` i `series/**`: zmiany tylko przez PR, wymagane zielone checki `Build on JDK 17`, `Build on JDK 25`, `Test coverage`, `Documentation site` i `DCO` na gałęzi aktualnej względem bazy, rozwiązane wątki przeglądu, liniowa historia, zakaz force-push i usuwania. Zatwierdzenie przez drugą osobę nie jest wymagane, dopóki projekt ma jednego opiekuna,
- tagi `*-v*` (np. `core-v0.1.0`): tworzy je tylko administrator repozytorium, nikt nie może ich usunąć ani przesunąć,
- metody scalania: tylko „Squash and merge”, z tytułem commita z tytułu PR i treścią z wiadomości commitów (`squash_merge_commit_title=PR_TITLE`, `squash_merge_commit_message=COMMIT_MESSAGES`),
- „Automatically delete head branches” włączone,
- aplikacja DCO sprawdzająca `Signed-off-by` w każdym commicie PR. Jej check `DCO` jest wymagany do scalenia.
