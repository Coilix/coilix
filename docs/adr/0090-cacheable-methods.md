# 0090: `@Cacheable` i `@CacheEvict` przez proxy traitu

- Status: proponowana
- Data: 2026-12-03
- Task: COILIX-00041 (krok 2)
- Rozwija: 0076 (moduł cache), 0022 (`@Async` przez proxy JDK)

## Kontekst

Moduł `cache` (ADR 0076) daje cache tylko przez kod: bean tworzy `Cache[K, V]` z `Caches.resource` i woła `getOrLoad`. Typowy przypadek, czyli wynik wolnej metody serwisu dla danych argumentów, wymaga wtedy osobnego beana cache i opakowania każdej metody. Task COILIX-00041 przewiduje adnotacje na metodach zwracających `IO[A]` albo `EitherT[IO, E, A]`, z zapisem tylko `Right`.

## Decyzja

- **Adnotacje** `@Cacheable(value, key)` i `@CacheEvict(value, key, allEntries)` w `02_annotations`. `value` to nazwa cache i jednocześnie klucz ustawień `coilix.caches.<nazwa>`. Kluczem wpisu jest lista argumentów wywołania albo argumentów z pozycji `key`, więc `@CacheEvict(key = Array(0))` na `change(part, price)` trafia we wpis `@Cacheable` na `price(part)`. `allEntries` opróżnia cały cache.
- **Proxy JDK traitu** jak przy `@Async`: `CacheDefinitionProcessor` (procesor definicji modułu `cache`) zamienia definicję beana na `CacheProxyFactory`, rejestruje bean pod traitem, który deklaruje metody, i dokłada zależność od `NamedCaches`. `CacheInvocationHandler` woła bean dopiero, gdy uruchomi się zwrócony efekt.
- **`IO[A]`** idzie przez `getOrLoad`, więc równoległe wywołania z tym samym kluczem wykonują metodę raz, a błąd niczego nie zapisuje. **`EitherT[IO, E, A]`** zapisuje wartość `Right`; `Left` wychodzi z ładowania jako `UncachedLeft`, więc cache nic nie zapisuje, a czekający na ten sam klucz dostają ten sam `Left`. `@CacheEvict` usuwa po sukcesie `IO`, a przy `EitherT` tylko po `Right`.
- **`NamedCaches`** (bean `namedCaches`, `ResourceIO`) otwiera cache po nazwie przy pierwszym użyciu przez `Caches.resource` i zamyka je z kontekstem. Aplikacja dostaje przez niego te same cache, np. do statystyk.
- Procesor odrzuca przy starcie metodę, która nie zwraca `IO` ani `EitherT`, ma obie adnotacje, nie nazywa cache, wskazuje w `key` nieistniejący argument albo nie jest zadeklarowana w traicie beana, oraz metody rozrzucone po kilku traitach (`InvalidCachedMethodException`).
- **Proxy jedno na drugim.** `@Async` i `@Cacheable` na jednym beanie dają dwa proxy, każde ze swoją zależnością na końcu argumentów fabryki. Wspólne wyszukiwanie traitów przeszło do `ProxyTraits` w `context`, a `ProxiedBean.unwrap` zdejmuje wszystkie warstwy proxy.

## Konsekwencje

- Moduł `cache` ma bean tworzony efektem, więc kontekst z nim buduje się przez `CoilixIOApp` albo testkit, a nie synchroniczny `build`.
- Wywołanie przez `this` w beanie omija proxy i nie korzysta z cache, jak przy `@Async`.
- `@Async` przyjmuje tylko `IO`, więc metoda `EitherT` z `@Cacheable` nie może być równocześnie `@Async`.
- Cache metod są typu `Cache[Any, Any]`: dwie metody z tą samą nazwą cache i tym samym kluczem dzielą wpis, więc różne metody powinny mieć różne nazwy cache.
