# 0076: Moduł cache w rdzeniu

- Status: proponowana
- Data: 2026-12-01
- Task: COILIX-00041 (krok 1)
- Rozwija: 0072 (projekt modułów web, security, cache i JSON)

## Kontekst

ADR 0072 ustalił moduł rdzenia `10_cache` na Caffeine z API na `IO`, deduplikacją ładowania, nazwanymi cache z `coilix.caches.<nazwa>` i zegarem cats-effect; wzorem jest `org.optimus.cache` z implicits (`CacheStoreF`, `CacheConfig`, `CacheBuilder`). Ten ADR zapisuje decyzje z implementacji pierwszego kroku.

## Decyzja

- **Moduł rdzenia `10_cache`** (`coilix-cache`, grupa `core`) zależy od `concurrency` i Caffeine 3.3.1 (Apache-2.0, z adnotacjami jspecify i Error Prone), bez Scaffeine. `CacheModule` dodaje beany `cachesSettings` i `caches`.
- **`Cache[K, V]` na `IO`**: `get`, `getOrLoad`, `put`, `invalidate`, `invalidateAll`, `size`, `statistics`. Klucze są typowane, a nie tekstowe jak w implicits, i wartość nie musi rozszerzać `CacheElement`; czas życia wartości daje funkcja `CacheOptions.timeToLive`.
- **Deduplikacja na `AsyncCache`**: `getOrLoad` wstawia nowy `CompletableFuture` przez `AsyncCache.get(key, mapping)` i po tożsamości zwróconego future'a wie, czy to ono ładuje, bez zmiennej jak w implicits. Nieudane i anulowane ładowanie usuwa swój future (`asMap().remove(key, future)`); czekający na anulowane ładowanie ładują sami, a na nieudane dostają jego błąd. Czekanie idzie przez `IO.async_` i `whenComplete`, bo `IO.fromCompletableFuture` anulowałby wspólny future przy anulowaniu czekającego.
- **`get` nie czeka na ładowanie w toku** (zwraca `None`), żeby odczyt nie blokował.
- **Czas z cats-effect**: Caffeine czyta czas synchronicznie, także poza `IO`, więc `CacheTicker` trzyma ostatni `IO.monotonic` w `AtomicLong` (wyjątek od wartu `ThreadPrimitives` z uzasadnieniem), a każda operacja najpierw go przesuwa. Czas nie cofa się. Executor Caffeine wykonuje zadania w miejscu, więc wygasanie i listener działają przy operacji, a testy przechodzą pod `TestControl`.
- **Czas życia przez `Expiry`**: krótszy z `time-to-live` i czasu wartości przy `prefer-shorter` (domyślnie), inaczej czas wartości; `refresh-on-access` liczy go od nowa przy odczycie.
- **Listener usunięć** to `IO` uruchamiane przez `Dispatcher.sequential` należący do zasobu cache; jego błędy trafiają do logu.
- **Ustawienia** `CachesSettings` są wiązane z `coilix` (pole `caches`), bo binder nie wiąże samej mapy przez `ClassTag`. Nazwa spoza configu dostaje domyślne `CacheSettings`.

## Konsekwencje

- Cache tworzy się w metodzie `@Bean` zwracającej `ResourceIO[Cache[K, V]]`; dwa beany z tą samą nazwą to dwa osobne cache z tymi samymi ustawieniami.
- `@Cacheable` i `@CacheEvict` przyjdą w kroku 2 przez proxy jak `@Async`.
- `size` czyści wygasłe wpisy przed liczeniem, więc jest dokładny dla wygasania, a przy limicie rozmiaru nadal przybliżony.
