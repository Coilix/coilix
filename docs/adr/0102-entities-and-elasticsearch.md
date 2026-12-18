# 0102: Model encji w rdzeniu i repozytorium na Elasticsearch

- Status: proponowana
- Data: 2026-12-17
- Task: COILIX-00049
- Rozwija: 0018 (numery modułów), 0021 i 0064 (wywołania między replikami), 0076 (cache), 0092 (metryki), 0095 (rejestry)

## Kontekst

Aplikacja potrzebuje trwałych encji: typowanych identyfikatorów, zapisu bez cichego nadpisywania cudzych zmian, zapytań, stron, numeracji dokumentów i indeksów zgodnych z typami w kodzie. Klient Elasticsearch daje tylko żądania, więc mapowania, rewizje, kursory i ponowienia każda aplikacja pisałaby sama. Inne moduły (GraphQL, autoryzacja) muszą znać encję i jej identyfikator, ale nie bazę.

## Decyzja

- **Model w rdzeniu, baza w module.** `14_entity` ma encję, identyfikatory, `Stored`, zapytania jako dane, strony, zmiany, sekwencje i interfejs `EntityRepository`, bez JSON-a i bez Elasticsearch. `40_elasticsearch` to moduł integracyjny na `31_json`, we własnej grupie wydań `elasticsearch`. Pusty `20_data` znika.
- **Encja opisana raz.** `EntityType` to companion encji z `@Registered`. Mapowanie wyprowadza makro z typu pól i adnotacji, jest ścisłe (`dynamic: strict`), a typ nie ma osobnego pliku mapowania.
- **Jedno repozytorium.** Encja i identyfikator wskazują swój `EntityType`, więc `EntityRepository` daje wyniki typowane typami zależnymi i nie trzeba beana na każdy typ.
- **Wyszukiwanie kilku typów naraz po jawnie podanych typach.** `searchAll[T]` dostaje listę typów, których encje rozszerzają `T`, i czyta je jednym żądaniem do ich aliasów. Pola zapytania i sortowania muszą mieć to samo mapowanie we wszystkich typach, bo Elasticsearch po cichu pomija indeksy bez pola; typy z różnych klastrów są błędem.
- **Identyfikator niesie kod typu, kubełek i czas.** Kod typu to ręczny numer, sprawdzany przy starcie. Z czasu wynika partycja, więc `get` nie szuka po wielu indeksach.
- **Każdy zapis sprawdza rewizję** (`if_seq_no`, `if_primary_term`). Konflikt to błąd typowany `ConcurrentModification`; `modify` czyta i zapisuje ponownie.
- **Instalator tylko dopisuje, a start sprawdza.** Aplikacja nie uruchamia się bez indeksu, pola albo licznika sekwencji i wypisuje wszystkie braki naraz. Zmiana typu pola wymaga reindeksacji, która jest poza modułem.
- **Przegrody zamiast pul wątków.** Każdy klaster ma osobne semafory odczytów i zapisów. Odpowiedzi 429 i 503 są ponawiane z rosnącym, losowym odczekaniem.
- **Cache encji jest włączany w typie encji.** Zapis usuwa wpis na wszystkich replikach i czeka na nie najwyżej `coilix.cluster.request-timeout`. Brak odpowiedzi nie cofa zapisu; granicą jest wtedy `ttl`.
- **Sekwencje bez gwarancji ciągłości.** Licznik podbija skrypt w Elasticsearch, a `blockSize` pozwala brać numery na zapas.
- **Tylko najnowszy Elasticsearch**, bez kodu zgodności ze starszymi wersjami.
- **Testkit na prawdziwej bazie.** `41_elasticsearch_testkit` to osobny artefakt, bo ciągnie Testcontainers. Daje jeden węzeł na JVM testów i osobny prefiks indeksów każdemu testowi. Atrapy w pamięci nie ma, bo nie odtworzyłaby rewizji, analizatorów ani odświeżania.

## Konsekwencje

- Aplikacja może używać typów encji bez Elasticsearch na classpath, a inna baza wymaga tylko nowej implementacji `EntityRepository` i `EntityDocument`.
- Testy repozytoriów wymagają Dockera. Demo działa bez bazy: beany encji powstają dopiero przy skonfigurowanym klastrze (profil `elasticsearch`), co jest wyjątkiem od zasady testowania każdej funkcji w demo.
- Testy modułu `40_elasticsearch` mają własny uchwyt kontenera, bo moduł nie może zależeć od swojego testkitu.
- Testkit ciągnie `jna`, z którego korzystamy na licencji Apache-2.0 (do wyboru z LGPL-2.1).
- Klucz YAML, który nie jest poprawną ścieżką configu, np. `"entity:product"`, jest czytany jako jeden klucz; inaczej nie dałoby się nadpisać ustawień cache encji w YAML-u.
