# COILIX-00007: Dokumentacja API i strona dokumentacji z wersjami i dwoma językami

## Cel

Publiczna strona `https://docs.coilix.dev` z przewodnikami dla programisty aplikacji po angielsku i po polsku, przełącznikiem wersji, changelogiem i dokumentacją API ze Scaladoc. Każda linia wydań ma własną wersję dokumentacji, a zasady pisania i publikacji są spisane i sprawdzane przez CI.

Narzędzie i adres wybiera [ADR 0010](../docs/adr/0010-docusaurus-documentation-site.md). Zasady są w [docs/process/documentation.md](../docs/process/documentation.md).

## Stan obecny

- Każdy publiczny element modułów `01`–`10` ma Scaladoc albo Javadoc (kroki 2–4).
- Szkielet `99_docs` jest gotowy (krok 5): projekt sbt `docs`, wspólna strona Scaladoc z Javadoc (`sbt docs/apiSite`), Docusaurus z językami EN i PL, przełącznikiem wersji i stroną `/changelog`, skrypty sprawdzające i job `Documentation site` w CI. Workflow publikacji `docs.yml` też jest gotowy.
- Na stronie są Getting started › First application i 28 przewodników w dziale Guides, w obu językach. Nie ma jeszcze działów Reference i Migration ani publikacji na `docs.coilix.dev`, która nastąpi przy `core-v0.1.0`.

## Zakres

Kolejne PR-y, każdy zostawia `master` w stanie gotowym do wydania:

1. **Projekt i zasady:** ADR 0010, `docs/process/documentation.md`, ten task.
2. **Scaladoc `05_context`.**
3. **Scaladoc `15_boot`.**
4. **Scaladoc `03_slf4s_plugin` i `10_demo`.**
5. **Szkielet `99_docs`:**
   - projekt sbt `docs` (bez publikacji) kompilujący `examples/next/` i budujący jedną stronę Scaladoc dla modułów `01`–`10` z Javadoc obok,
   - Docusaurus w `99_docs/website/` z językami EN i PL, przełącznikiem wersji, stroną changelogu i stałymi działami menu,
   - skrypty sprawdzające z sekcji „Sprawdzenia w CI” zasad i krok w CI, który buduje stronę w PR bez publikacji.
6. **Przewodniki:** Getting started, Guides i Reference w obu językach, z przykładami w `examples/next/`. Jeden dział na PR.
7. **Publikacja** (według ADR 0011, razem z krokiem 5 z COILIX-00009):
   - sekcja `core` pod `/core/`, tryb publikacji tylko z wydanymi liniami, API pod `/api/<grupa>/<linia>/` i kopia przewodników nowej linii w `npm run prepare-release` (zrobione),
   - `.github/workflows/docs.yml` przy tagu i ręcznie, z lychee przed publikacją (zrobione),
   - gałąź `gh-pages`, GitHub Pages z domeną `docs.coilix.dev`, rekord CNAME w Cloudflare (akcja ręczna opiekuna).

## Proponowany projekt

Szczegóły (struktura katalogów, menu, tłumaczenia, wersje, changelog, publikacja) są w [docs/process/documentation.md](../docs/process/documentation.md). Ten task nie powtarza ich, żeby było jedno źródło.

Ustalenia z kroku 5:

- Jedna strona Scaladoc nie wymaga sbt-unidoc. Projekt `docs` nadpisuje `Compile / doc / tastyFiles` plikami TASTy publikowanych modułów i dokłada classpath pluginu `@Slf4s` do `Compile / doc / dependencyClasspath`.
- `raw-loader` działa w Docusaurusie 3, ale alias `@examples` wymaga małej wtyczki z `configureWebpack` (`coilix-examples` w `docusaurus.config.ts`).
- Licencje npm sprawdza własny skrypt `scripts/check-licenses.mjs`, który czyta pole `license` z `package-lock.json`, bez dodatkowej zależności.

## Kryteria akceptacji

1. Każdy publiczny element w `src/main` modułów `01`–`10` ma Scaladoc albo Javadoc zgodny z `CLAUDE.md`.
2. `docs.coilix.dev` pokazuje przewodniki po angielsku (`/core/`) i po polsku (`/pl/core/`), przełącznik wersji z wydanymi liniami, stronę `/changelog` i dokumentację API dla każdej wydanej linii.
3. Wszystkie sprawdzenia z sekcji „Sprawdzenia w CI” zasad działają w CI i przerywają build.
4. PR wydania `X.Y.0` tworzy wersję `X.Y` przez `npm run prepare-release`, a tag i ręczne uruchomienie publikują stronę.
5. `CLAUDE.md` opisuje moduł `99_docs` (tabela modułów, komendy).

## Poza zakresem

- Strona główna projektu pod `coilix.dev`.
- Wyszukiwarka pełnotekstowa (osobny task, gdy będzie rozwiązanie z obsługą polskiego albo zgłoszenie do Algolia DocSearch).
- Tłumaczenie changelogu i dokumentacji API.

## Ryzyka i otwarte pytania

- Utrzymanie dwóch języków podwaja pracę przy tekstach. CI pilnuje, żeby żadna strona nie została bez tłumaczenia.
- Przy wydaniu poprawkowym starszej linii (np. `0.1.1` po `0.2.0`) workflow nadpisuje tylko `/api/0.1/` i nie zmienia wersji domyślnej strony.
