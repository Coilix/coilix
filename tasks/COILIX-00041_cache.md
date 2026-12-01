# COILIX-00041: Cache w rdzeniu (`cache`)

> Projekt uzgodniony z opiekunem 2026-12-01 (ADR 0072). Wzorem jest `org.optimus.cache` z implicits (`CacheStoreF`, `CacheConfig`, `CacheBuilder` na Scaffeine); koncepcje, nie kod.

## Cel

Każdy moduł (JWKS i tokeny w `keycloak`, dane z bazy, odpowiedzi zewnętrznych usług) używa jednego cache na `IO`, konfigurowanego z `coilix.caches.<nazwa>`, z deduplikacją równoległego ładowania i statystykami. Później cache na adnotacjach jak w Springu.

## Stan obecny

- Coilix nie ma cache. Implicits ma nazwane cache na Caffeine (przez Scaffeine) z TTL globalnym albo per element, `maxSize`, odświeżaniem przy dostępie, `getOrUpdate` z deduplikacją, statystykami, listenerem usunięć i zegarem z `OxClock` jako tickerem. Bulldozer używa go m.in. dla JWKS i zwalidowanych tokenów.

## Zakres

1. **Moduł rdzenia `10_cache`** na Caffeine bezpośrednio (Apache-2.0, bez ciężkich zależności), bez Scaffeine.
2. **API na `IO`**: `getOrLoad(key)(load)` z deduplikacją, `get`, `put`, `invalidate`, `invalidateAll`, `size`, statystyki. TTL globalny albo wyliczany per element, `max-size`, odświeżanie przy dostępie, listener usunięć.
3. **Nazwane cache z configu** (`coilix.caches.<nazwa>`) i czas z `Clock` cats-effect jako ticker Caffeine, więc testy przez `TestControl`.
4. **Adnotacje** (krok 2): `@Cacheable("nazwa")` i `@CacheEvict("nazwa")` na metodach traitu zwracających `IO[A]` albo `EitherT[IO, E, A]` (z `EitherT` zapisywany tylko `Right`), przez proxy JDK jak `@Async` (`AsyncProxyFactory`). Działa przy wołaniu przez trait, nie przez `this`.

## Kroki

1. Moduł i API programowe. Zrobione (ADR 0076).
2. `@Cacheable`/`@CacheEvict`.

## Kryteria akceptacji

1. Równoległe `getOrLoad` tego samego klucza wykonują ładowanie raz.
2. TTL i `max-size` z configu działają na kontrolowanym zegarze.
3. `@Cacheable` na metodzie z `EitherT` zapisuje `Right` i nie zapisuje `Left`, a `@CacheEvict` usuwa wpis.
4. Licencja Caffeine przechodzi `sbt checkLicenses`, a moduł nie zależy od modułów funkcji.
