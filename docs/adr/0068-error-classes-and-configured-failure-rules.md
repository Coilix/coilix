# 0068: Klasy błędów i reguły obsługi błędów z configu

- Status: proponowana
- Data: 2026-11-30
- Task: COILIX-00026 (krok 6, część 2)
- Rozwija: 0067 (obsługa błędów pojedynczych elementów)

## Kontekst

ADR 0067 dał `FailureHandling` w kodzie procesora. Zostały dwie rzeczy ze szkicu COILIX-00026: aplikacja chce raz powiedzieć, które wyjątki są przejściowe, a które trwałe, zamiast powtarzać typy w każdym procesorze, a operator chce zmienić reakcję na błąd (np. zamiast restartu wysłać element do dead letter) bez nowego builda. Kryterium 20 taska: `failures` z configu zastępuje reguły z kodu, a nieznana klasa wyjątku w configu to błąd startu.

## Decyzja

- **`ErrorClass`**: `Transient`, `Permanent`, `Unclassified`. **`ErrorClassifier`** to bean modułu `processing`, wspólny dla wszystkich procesorów, podmieniany własnym beanem (`@ConditionalOnMissingBean`, jak `DeadLetterQueue`), a nie komponent z `ConfigPath`, bo moduły funkcji wystawiają punkty rozszerzeń jako beany. Domyślny `ConfiguredErrorClassifier` czyta `coilix.processors.error-classes.transient` i `permanent` (pełne nazwy klas, dopasowanie z podklasami i przyczynami w łańcuchu, `permanent` najpierw); domyślnie przejściowe są `TimeoutException`, `SocketTimeoutException` i `ConnectException`. Nazwa, która nie jest klasą wyjątku, przerywa start (`ConfigurationException`).
- **Reguła po klasie błędu**: `FailureHandling.on(ErrorClass.Transient)(decyzja)`. `FailureRule.matches` dostaje błąd i jego klasę, a `StatelessRun` pyta klasyfikator raz na błąd; `FiberEngine` dostaje klasyfikator obok kolejki dead letter.
- **`failures` w configu** procesora albo `defaults` (`FailureSettings`, wiązane binderem configu): `rules` zastępują wszystkie reguły z kodu, `poison` jego `poisonAfter`, `otherwise` decyzję domyślną, a część nieustawiona zostaje z kodu. Częściowe nadpisanie pojedynczych reguł odrzuciliśmy: reguły działają po kolei, więc wstawianie ich między reguły kodu byłoby nieczytelne.
- **Kształt reguły**: `on` (typ wyjątku), `error-class`, `stage` (`process`, `acknowledge`) i `decision` jako sekcja z `name` (`restart`, `stop`, `skip`, `dead-letter`, `pause`, `retry`) oraz `attempts`, `backoff` (pola `Backoff`), `after-retries` i `pause`. Sekcja zamiast tekstu w rodzaju `retry 5 then pause 1m`, bo binder sprawdza typy i czasy bez własnego parsera.
- **Walidacja**: `FailureSettings.applyTo` zbiera wszystkie problemy (nieznany typ, klasa, etap, decyzja), a wynik przechodzi tę samą walidację co reguły z kodu (ADR 0067). Błąd to `ProcessingSetupError.InvalidFailureHandling` z listą problemów.
- **Przekazanie do silnika**: assembler wylicza obsługę błędów `StatelessProcessor` z kodem i configiem i zapisuje ją w `ResolvedProcessorSettings.failures`, a manager przekazuje ją przez `Shard.failures`, tak jak `drain-timeout`. `ProcessorEngine.start` się nie zmienia.

## Konsekwencje

- Wyjątki biblioteki (np. sterownika bazy) da się oznaczyć jako przejściowe w jednym miejscu, a procesory piszą reguły po klasie błędu.
- Operator zmienia reakcję na błędy w `application.yaml`; błąd w configu wychodzi przy starcie, nie przy pierwszym nieudanym elemencie.
- Klasyfikator i reguły z configu działają tylko dla `StatelessProcessor`; `IOProcessor` i `StreamProcessor` dalej restartują shard po błędzie.
- `replay` dead letter na właściwą replikę zostaje do kroku 10 COILIX-00026, bo potrzebuje sterowania przez `ClusterClient`.
