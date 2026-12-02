# COILIX-00041: Cache w rdzeniu (`cache`)

> Projekt uzgodniony z opiekunem 2026-12-01 (ADR 0072).

## Cel

Każdy moduł (JWKS i tokeny w `keycloak`, dane z bazy, odpowiedzi zewnętrznych usług) używa jednego cache na `IO`, konfigurowanego z `coilix.caches.<nazwa>`, z deduplikacją równoległego ładowania i statystykami. Później cache na adnotacjach jak w Springu.

## Stan obecny

- Task zrobiony: moduł `10_cache` z API programowym (ADR 0076) i adnotacjami `@Cacheable`/`@CacheEvict` przez proxy traitu (ADR 0090).
- Coilix nie ma cache. Potrzebne są nazwane cache na Caffeine z TTL globalnym albo per element, `maxSize`, odświeżaniem przy dostępie, ładowaniem z deduplikacją, statystykami, listenerem usunięć i zegarem jako tickerem, m.in. dla JWKS i zwalidowanych tokenów.

## Zakres

1. **Moduł rdzenia `10_cache`** na Caffeine bezpośrednio (Apache-2.0, bez ciężkich zależności), bez Scaffeine.
2. **API na `IO`**: `getOrLoad(key)(load)` z deduplikacją, `get`, `put`, `invalidate`, `invalidateAll`, `size`, statystyki. TTL globalny albo wyliczany per element, `max-size`, odświeżanie przy dostępie, listener usunięć.
3. **Nazwane cache z configu** (`coilix.caches.<nazwa>`) i czas z `Clock` cats-effect jako ticker Caffeine, więc testy przez `TestControl`.
4. **Adnotacje** (krok 2): `@Cacheable("nazwa")` i `@CacheEvict("nazwa")` na metodach traitu zwracających `IO[A]` albo `EitherT[IO, E, A]` (z `EitherT` zapisywany tylko `Right`), przez proxy JDK jak `@Async` (`AsyncProxyFactory`). Działa przy wołaniu przez trait, nie przez `this`.

## Kroki

1. Moduł i API programowe. Zrobione (ADR 0076).
2. `@Cacheable`/`@CacheEvict`. Zrobione (ADR 0090).

## Kryteria akceptacji

1. Równoległe `getOrLoad` tego samego klucza wykonują ładowanie raz.
2. TTL i `max-size` z configu działają na kontrolowanym zegarze.
3. `@Cacheable` na metodzie z `EitherT` zapisuje `Right` i nie zapisuje `Left`, a `@CacheEvict` usuwa wpis.
4. Licencja Caffeine przechodzi `sbt checkLicenses`, a moduł nie zależy od modułów funkcji.
