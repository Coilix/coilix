# COILIX-00058: Interpolacja zamiast sklejania tekstu przez `+`

## Cel

Cały kod sbt (moduły, testy, `tools/`, `project/`, przykłady w `99_docs`) skleja tekst interpolacją `s"..."` albo `mkString`, a nie operatorem `+`, zgodnie z zasadą w `CLAUDE.md`. Zasadę pilnuje wart, żeby nowe miejsca nie wracały.

## Stan obecny

- Zasada jest w `CLAUDE.md` (sekcja „Zasady kodu”) od 2026-12-16, ale kod sprzed niej skleja tekst przez `+` w wielu modułach, np.:
  - `01_common`: `IdCodec` (`core + masked + ...`, `IdAlphabet.encode(...) + IdAlphabet.encode(...)`), `i18n`;
  - `06_concurrency`: `ExecutorServiceBlockingExecutor`, `ExecutorServiceTaskExecutor` (`settings.threadNamePrefix + "*"`);
  - `16_testkit`: `DefaultTestContextFactory` (`FatalErrorSettings.path + ".action"`);
  - `35_opentelemetry`: `PrometheusText` (`help + s"# TYPE ..." + ...`, `pair._1 + "=\"" + ...`);
  - `34_keycloak_admin`, `90_demo` i testy kilku modułów.
- Szukanie wzorcem po tekście nie wystarcza: `a + b` dwóch zmiennych typu `String` nie ma cudzysłowu, więc pełną listę da dopiero wart.

## Zakres

1. **Wart `StringConcatenation`** w `tools/warts`: zgłasza wywołanie `String.+` (także `+` z `Any` po prawej i `"" + x`), nie zgłasza `+` liczb, `+:`/`:+` kolekcji ani `s"..."`; wyłączany przez `@SuppressWarnings` z uzasadnieniem. Testy munit z `WartTestTraverser` (zgłaszany, niezgłaszany, wyłączony), dopisany do `coilixWarts` w `build.sbt`.
2. **Poprawa wszystkich miejsc** zgłoszonych przez wart w `src/main` i `src/test` każdego modułu, w `tools/` i w przykładach `99_docs`: `s"..."` albo `mkString`, a przy długim tekście kilka małych metod zamiast jednej długiej interpolacji. Pliki buildu (`project/*.scala`, `build.sbt`) poprawia się ręcznie, bo wart ich nie obejmuje.
3. Pliki z przewodników (`99_docs/website`) z blokami kodu Scali sprawdza się ręcznie wyszukiwaniem.

## Kryteria akceptacji

- `sbt testFull` przechodzi z wartem `StringConcatenation` w `coilixWarts`, bez `@SuppressWarnings` poza uzasadnionymi wyjątkami (np. kod wydajnościowy z pomiarem).
- Zachowanie się nie zmienia: testy modułów przechodzą bez zmian oczekiwanych tekstów.

## Poza zakresem

- `StringBuilder` i składanie dużych tekstów w pętlach: osobna decyzja, jeśli pomiar pokaże potrzebę.
- Zmiana treści komunikatów; task zmienia tylko sposób sklejania.
