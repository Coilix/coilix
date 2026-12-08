# 0100: Metryki cache z rejestru otwartych cache

- Status: proponowana
- Data: 2026-12-06
- Task: COILIX-00057
- Rozwija: 0076 (cache), 0092 (metryki na OpenTelemetry)

## Kontekst

Cache Caffeine zbierają statystyki (`record-statistics`), ale aplikacja widziała je tylko przez `Cache.statistics` cache, który sama trzyma. Cache tworzą `caches`, `namedCaches` i moduły (np. klucze Keycloaka), więc moduł metryk nie miał skąd wiedzieć, jakie cache są otwarte. `10_cache` ma niższy numer niż `13_metrics`, więc to metryki mogą zależeć od cache, a nie odwrotnie.

## Decyzja

- **`CacheRegistry` w `10_cache`** (bean `cacheRegistry`): `CaffeineCache.resource` rejestruje cache na czas życia zasobu, więc rejestr zna każdy cache z `caches`, także otwarty poza `namedCaches`. `current` daje `CacheSnapshot` dla każdej nazwy (statystyki i rozmiar zsumowane dla cache o tej samej nazwie), `snapshot` to samo w `IO`.
- **Odczyt synchroniczny**: OpenTelemetry zbiera obserwowane instrumenty w wywołaniu zwrotnym poza `IO` (u nas wewnątrz `IO` renderowania tekstu Prometheusa), więc rejestr trzyma cache w `AtomicReference`, a wpis czyta statystyki i rozmiar Caffeine funkcjami bez efektów `IO`.
- **`CacheMetrics` w `13_metrics`** (bean `cacheMetrics`, `ResourceIO`): obserwowane liczniki `coilix_cache_requests_total{cache,result}`, `coilix_cache_loads_total{cache,result}`, `coilix_cache_evictions_total{cache}` i wskaźnik `coilix_cache_size{cache}`, zamykane z kontekstem. Cache bez statystyk raportuje tylko rozmiar. Bez beana rejestru (moduł cache wyłączony) metryk cache nie ma.
- `13_metrics` zależy od `10_cache`.

## Konsekwencje

- Wartości liczy Caffeine, a metryka czyta je przy zbieraniu, więc operacje cache nie płacą za metryki.
- Etykieta `cache` to nazwa z `coilix.caches`, więc liczba serii zależy od liczby nazw, a nie od kluczy.
- `Caches.default` i `CaffeineCache.resource` bez rejestru dostają własny pusty rejestr, więc kod poza kontekstem działa jak wcześniej.
