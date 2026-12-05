# Taski

Backlog kolejnych etapów implementacji. Jeden plik to jeden task. Identyfikator `COILIX-NNNNN` wyznacza kolejność realizacji i jest tym samym numerem, którym zaczynają się wiadomości commitów. `COILIX-00000` oznacza zmiany spoza tasków (szkielet projektu, build, narzędzia).

| ID | Task | Priorytet | Status |
|---|---|---|---|
| COILIX-00001 | [Wsparcie `@Slf4s` w IntelliJ](COILIX-00001_intellij_slf4s_support.md) | najwyższy | przeniesiony do [Coilix/coilix-intellij](https://github.com/Coilix/coilix-intellij) (ADR 0014), sprawdzony ręcznie w IDE |
| COILIX-00002 | [Uruchamianie aplikacji w stylu Spring Boot](COILIX-00002_spring_like_startup.md) | wysoki | zrobiony |
| COILIX-00003 | [Konfiguracja: pliki, `@Value`, `@Configuration` i nadpisywanie komponentów](COILIX-00003_configuration.md) | wysoki | zrobiony |
| COILIX-00004 | [Cykl życia beanów: `@PostConstruct` i `@PreDestroy`](COILIX-00004_bean_lifecycle.md) | wysoki | zrobiony |
| COILIX-00005 | [Zarządzanie wątkami](COILIX-00005_thread_management.md) | średni | zrobiony (`06_concurrency`, `@Scheduled`, `@Async`, pula obliczeniowa i `BlockingExecutor`, przekazywanie MDC; ADR 0020, 0022, 0028 i 0029) |
| COILIX-00006 | [Legalność, licencjonowanie i publikacja](COILIX-00006_legal_and_publication.md) | wysoki | zrobiony ([docs/legal](../docs/legal/README.md)) |
| COILIX-00007 | [Dokumentacja API i strona na GitHub Pages z wersjami](COILIX-00007_documentation_site.md) | wysoki | w trakcie: Scaladoc, Javadoc, szkielet `99_docs` i workflow publikacji gotowe, dalej przewodniki; strona wyjdzie z `core-v0.1.0` |
| COILIX-00008 | [Nazwa Coilix, licencja, przestrzeń nazw i metadane publikacji](COILIX-00008_license_and_publication_setup.md) | wysoki | zrobiony |
| COILIX-00009 | [Wersjonowanie, kompatybilność i proces wydań](COILIX-00009_versioning_and_releases.md) | wysoki | wersje, CI, publikacja i grupy wydań z ADR 0011 gotowe (changelog, grupy w buildzie, wydanie przy tagu grupy, publikacja strony); zostało TASTy-MiMa (plugin IntelliJ i jego Marketplace w `coilix-intellij`, ADR 0014) |
| COILIX-00010 | [Niezależność modułów opcjonalnych](COILIX-00010_module_independence.md) | wysoki | zrobiony (`security-web` odłożony do pierwszej integracji, przenumerowanie w ADR 0018) |
| COILIX-00011 | [Proces developmentu i model gałęzi](COILIX-00011_development_workflow.md) | wysoki | zrobiony |
| COILIX-00012 | [Kolejność tworzenia przy zależnościach `Option[T]` i `List[T]`](COILIX-00012_optional_dependency_ordering.md) | wysoki | zrobiony |
| COILIX-00013 | [Wsparcie testów (`coilix-testkit`)](COILIX-00013_testkit.md) | wysoki | zrobiony (`16_testkit`, demo w `90_demo`, ADR 0016) |
| COILIX-00014 | [Profile i warunkowe beany](COILIX-00014_profiles_and_conditions.md) | wysoki | zrobiony |
| COILIX-00015 | [Zasięgi beanów i leniwe tworzenie](COILIX-00015_bean_scopes.md) | średni | zrobiony (`@Prototype`, `@Lazy`, `Provider[T]`, ADR 0030) |
| COILIX-00016 | [Zdarzenia aplikacji (`events`)](COILIX-00016_application_events.md) | wysoki | zrobione (fazy zamykania, `RetryPolicy`, moduł `08_events`, zdarzenia frameworka i testkit, ADR 0024–0026) |
| COILIX-00017 | [Benchmarki startu](COILIX-00017_startup_benchmarks.md) | średni | do zrobienia |
| COILIX-00018 | [Szablon nowego projektu](COILIX-00018_project_template.md) | niski | do zrobienia, po pierwszym wydaniu |
| COILIX-00019 | [Przestrzeń nazw `dev.coilix`](COILIX-00019_dev_coilix_namespace.md) | najwyższy | zrobiony |
| COILIX-00020 | [Integracja z cats-effect (`IO`)](COILIX-00020_effect_types.md) | wysoki | zrobiony: kroki 1–5 (ADR 0019, 0028, 0031–0035), moduły cats-effect połączone z rdzeniem (ADR 0045), most MDC dla fiberów (ADR 0054); beany generyczne w `F[_]` wycofane przez COILIX-00032 (ADR 0043) |
| COILIX-00021 | [Audyt podobieństwa kodu do publicznych projektów](COILIX-00021_code_similarity_audit.md) | średni | do zrobienia, przed pierwszym wydaniem |
| COILIX-00022 | [Typy wartości, enumy, walidacja i `EditOption`](COILIX-00022_value_types.md) | wysoki | zrobiony w rdzeniu, mapowanie kolumn czeka na moduł `data` |
| COILIX-00023 | [Moduł HTTP (`web`)](COILIX-00023_http.md) | wysoki | w trakcie: krok 1 zrobiony (ADR 0074): moduł `21_web` na http4s i Emberze, kontrakt-trait z `derives HttpEndpoints` i `@Controller`, błędy z `HttpError` i `@ErrorConverter`, filtry, port zarządzania, domyślna odmowa, `WebTestClient`; krok 2 (JSON przez `web-circe`) zrobiony w COILIX-00024 (ADR 0075) |
| COILIX-00024 | [Serializacja JSON: uchwyty, opis kształtu i most do HTTP](COILIX-00024_serialization.md) | wysoki | zrobiony (krok 1: uchwyty i `web-circe`, ADR 0075; krok 2: `Shape` i dyskryminator, ADR 0093) |
| COILIX-00025 | [GraphQL na Sangrii](COILIX-00025_graphql.md) | wysoki | do przeprojektowania nad taśmą CQRS (ADR 0096), po COILIX-00051; moduły `38_graphql` i `39_web_graphql` |
| COILIX-00026 | [Przetwarzanie w tle (`processing`)](COILIX-00026_background_processing.md) | wysoki | w trakcie: kroki 1–4 zrobione (ADR 0017 i 0037: moduł `27_processing`, shardy, nadzór i `ProcessorManager`); style procesorów przeszły na `IO` i fs2 w COILIX-00032 (`IOProcessor`, `StreamProcessor` ze źródłem jako `fs2.Stream` zamiast `InputSource`, ADR 0044 i 0048) i jest pierwszy konektor, `processing-kafka` (ADR 0060); statystyki shardów i zdarzenia procesorów (ADR 0063) zamykają krok 5, krok 6: `StatelessProcessor` z `FailureHandling` i dead letter (ADR 0067), klasy błędów i reguły z configu (ADR 0068), krok 7: `Concurrency` i `BatchProcessor` (ADR 0069), krok 8: `StatefulProcessor` (ADR 0070), krok 9: `pause`, `resume` i `ProcessingHealth` (ADR 0071); krok 10 odłożony do COILIX-00039/00023, krok 12 nieaktualny (ADR 0072), zostają przewodnik z manifestem (11) i konektory (13) |
| COILIX-00027 | [Klaster replik (`cluster`)](COILIX-00027_cluster.md) | wysoki | w trakcie: krok 1 zrobiony (`07_cluster`, tożsamość repliki, ADR 0021), krok 2 część 1: wywołania między replikami z transportem `in-memory` (ADR 0064); członkostwo statyczne od operatora zamiast heartbeatu i epoki (ADR 0066); dalej `cluster-grpc` przy pierwszym użyciu |
| COILIX-00028 | [Statyczne kontrole zasad kodu](COILIX-00028_static_code_checks.md) | wysoki | w trakcie: kroki 2 i 3 zrobione (ADR 0038: `tools/warts`, `ConsoleOutput`, `Wart.AsInstanceOf`, `ClassParameterInApi`, `ThreadPrimitives` z COILIX-00031), dalej krok 4 (reguły scalafix) |
| COILIX-00029 | [Integracja z Pekko Streams](COILIX-00029_pekko_streams.md) | wysoki | zastąpiony przez COILIX-00032 (ADR 0043); moduł `25_pekko` usunięty |
| COILIX-00030 | [Diagnostyka i błędy fatalne](COILIX-00030_diagnostics_and_fatal_errors.md) | wysoki | w toku (krok 1 z 3: błędy fatalne wyłączają aplikację, ADR 0027; w kroku 2 eksperyment z zakleszczeniami wątków wirtualnych zrobiony, ADR 0039, i moduł `09_diagnostics` ze zdrowiem i kontrolami wątków platformowych, ADR 0040; zostały wątki wirtualne) |
| COILIX-00031 | [Runtime na `IO`, komponenty aplikacji w tagless final](COILIX-00031_effectful_runtime.md) | najwyższy | w trakcie: krok 1 (ADR 0042) i krok 7: cats-effect w rdzeniu, jedno wejście `CoilixIOApp` (ADR 0045) słuchacze kontekstu w `IO` (ADR 0047) kontekst w `Resource` bez `unsafeRun*` poza `SynchronousLifecycle` (ADR 0049) krok 4: szyna zdarzeń na `IO` (ADR 0055), krok 10: błędy typowane kontenera i startu w `EitherT` (ADR 0050) konfiguracji (ADR 0051) procesorów tła (ADR 0052) i zdarzeń (ADR 0053); krok 5: `@Scheduled` na fiberach (ADR 0056) i `@Async` w `IO` (ADR 0057); krok 6: diagnostyka w `IO` (ADR 0058), krok 8: wart `ThreadPrimitives`, krok 9: `case class` w modułach kontenera; krok 3 zrobiony w kroku 4 COILIX-00032, krok 2 (wiązanie `F[_]` z `IO`) wycofany przez COILIX-00032 (ADR 0043) |
| COILIX-00032 | [IO, Resource i fs2 zamiast Pekko i tagless final](COILIX-00032_io_resource_fs2.md) | najwyższy | w trakcie: kroki 1–3 (ADR 0043, usunięcie wiązania `F[_]`, usunięcie Pekko i fs2 w rdzeniu), krok 4 (procesory na `IO` i fiberach, ADR 0044, i `StreamProcessor` z opróżnianiem i `drain-timeout`, ADR 0048), krok 5 część 1: moduł `kafka` z nazwanymi klientami i `KafkaAdmin` (ADR 0059), część 2: `processing-kafka` z `KafkaProcessor` (ADR 0060), część 3: offsety usunięte przez retencję (`consumer.removed-offsets`, ADR 0061); dalej krok 6: `web` na http4s |
| COILIX-00033 | [Logowanie: logF i backend z poziomami z configu](COILIX-00033_logging.md) | najwyższy | w trakcie: kroki 1 i 2 (ADR 0046, `logF` z `@Slf4s`, moduł `logging`), dalej krok 3: `logF` w `coilix-intellij` |
| COILIX-00034 | [Komunikaty błędów z kluczem i moduł tłumaczeń w rdzeniu](COILIX-00034_translatable_messages.md) | wysoki | zrobione (`Message`, moduł `12_i18n`, katalogi komunikatów z generatorem plików i ich kontrolą w testach, błędy Coilix i problemy `web` w języku czytelnika, ADR 0088, 0089) |
| COILIX-00035 | [Uniwersalne źródła, przepływy i ujścia procesorów Kafki](COILIX-00035_kafka_processor_sources_and_sinks.md) | wysoki | do zrobienia: zapisane jako usprawnienie na przyszłość (uwaga opiekuna z 2026-11-28) |
| COILIX-00036 | [Alias `ResourceIO` i cykl życia serwisów](COILIX-00036_resource_io_and_lifecycle.md) | średni | zrobiony (`ResourceIO` i `ServiceLifecycle` w `common`, rozpoznawany przez skaner metod cyklu życia, ADR 0062) |
| COILIX-00037 | [Warunki startu wnoszone przez moduły](COILIX-00037_startup_preconditions.md) | wysoki | do omówienia: pomysł opiekuna z 2026-11-28 |
| COILIX-00038 | [Protobuf w rdzeniu](COILIX-00038_protobuf.md) | wysoki | zrobiony (`ProtoCodec` w `common`, `@ProtoNumber`, `ProtoFile`, endpointy klastra i `TopicCodec.proto`, ADR 0065) |
| COILIX-00039 | [Operator Kubernetes dla stacku Coilix](COILIX-00039_kubernetes_operator.md) | wysoki | do omówienia: zapowiedź opiekuna z 2026-11-30 (pody API i pody procesorów) |
| COILIX-00040 | [Model autoryzacji w rdzeniu (`security`)](COILIX-00040_security_core.md) | wysoki | zrobiony (ADR 0073): moduł rdzenia `11_security` z `Principal`, rolami i uprawnieniami jako kod, `@Public`/`@RolesAllowed`/`@Requires` czytanymi makrem `AccessRules`, `AccessPolicy`, `PermissionResolver`, `Authenticator` |
| COILIX-00041 | [Cache w rdzeniu (`cache`)](COILIX-00041_cache.md) | wysoki | zrobiony (moduł `10_cache` na Caffeine z `Cache[K, V]` w `IO`, nazwane cache z configu i zegar cats-effect, ADR 0076; `@Cacheable`/`@CacheEvict` przez proxy traitu, ADR 0090) |
| COILIX-00042 | [Keycloak: walidacja tokenów i pełne Admin API (`keycloak`, `keycloak-admin`)](COILIX-00042_keycloak.md) | wysoki | zrobiony |
| COILIX-00043 | [Enumy zamiast tekstu o stałym zbiorze wartości](COILIX-00043_enums.md) | średni | zrobiony (ADR 0091): `@EnumOther`, otwarte enumy w `keycloak-admin`, enumy ustawień `web`, `kafka`, `keycloak` i `processing` |
| COILIX-00044 | [Metryki na OpenTelemetry i zgłaszanie nieznanych wartości](COILIX-00044_metrics.md) | wysoki | zrobiony (ADR 0092): moduły `13_metrics` i `35_opentelemetry`, `/metrics` w `web`, metryki żądań i procesorów, ostrzeżenie i licznik nieznanych wartości otwartych enumów; metryki cache, Kafki i Keycloaka osobno |
| COILIX-00045 | [Subskrypcje GraphQL w drodze CQRS](COILIX-00045_graphql_subscriptions.md) | wysoki | do omówienia, po COILIX-00025 |
| COILIX-00046 | [GraphQL w aplikacji demo](COILIX-00046_graphql_demo.md) | wysoki | do zrobienia, po serii GraphQL |
| COILIX-00047 | [Klient HTTP i klient GraphQL](COILIX-00047_http_and_graphql_client.md) | średni | do zrobienia |
| COILIX-00048 | [Batching zapytań i persisted queries w GraphQL](COILIX-00048_graphql_batching_persisted_queries.md) | niski | do zrobienia |
| COILIX-00049 | [Warstwa danych, Elasticsearch i dynamiczne zapytania](COILIX-00049_data_layer.md) | wysoki | do omówienia |
| COILIX-00050 | [Rejestry obiektów oznaczonych adnotacją](COILIX-00050_registries.md) | wysoki | zrobione (ADR 0095) |
| COILIX-00051 | [Taśma komend CQRS (`cqrs`)](COILIX-00051_cqrs_command_line.md) | najwyższy | do zrobienia: projekt uzgodniony (ADR 0096), moduł `36_cqrs` |
| COILIX-00052 | [Komendy CQRS przez Kafkę (`cqrs-kafka`)](COILIX-00052_cqrs_kafka.md) | wysoki | do zrobienia, po COILIX-00051 |
| COILIX-00053 | [Opóźnione wykonanie zadań (`DelayedTasks`)](COILIX-00053_delayed_tasks.md) | wysoki | do zrobienia, po COILIX-00051 |

Zależności między taskami:

- COILIX-00003 korzysta z `ApplicationArguments` z COILIX-00002 (opcje z linii poleceń nadpisują config).
- COILIX-00004 potrzebuje zamykania kontekstu, które wprowadza COILIX-00002 (shutdown hook).
- COILIX-00005 korzysta z `@PreDestroy` i zamykania kontekstu z COILIX-00004, żeby wyłączać pule wątków, a rozmiary pul czyta z configu z COILIX-00003.
- COILIX-00006 nie zależy od innych tasków, ale musi być skończony przed pierwszą publikacją.
- COILIX-00007: Scaladoc w kodzie i moduł `99_docs` można robić od razu, ale publikacja na GitHub Pages czeka na upublicznienie repozytorium i wersję z tagu z COILIX-00009.
- COILIX-00008 wymaga zatwierdzonych decyzji z COILIX-00006. Zmiana pakietów dotyka całego kodu, więc warto ją zrobić przed COILIX-00007 (Scaladoc linkuje pełnymi nazwami).
- COILIX-00010 zmienia zestaw publikowanych modułów, więc musi być przed pierwszym wydaniem z COILIX-00009.
- COILIX-00009 wymaga COILIX-00008 (metadane POM, przestrzeń nazw).
- COILIX-00011 opisuje proces, według którego realizowane są taski od COILIX-00008. Ochrona gałęzi działa od upublicznienia repozytorium 2026-11-02.
- COILIX-00012 to poprawka błędu, warto ją zrobić przed COILIX-00013 i COILIX-00014, które dokładają kolejne źródła beanów.
- Numery katalogów nowych modułów wynikają z zakresów z ADR 0018, bez przenumerowania istniejących.
- COILIX-00014 korzysta z `CoilixModule` z COILIX-00010 (`@ConditionalOnMissingBean` dla beanów z modułów).
- COILIX-00015 zmienia `RegisteredBean`, z którego korzysta `@PreDestroy` z COILIX-00004, więc idzie po nim.
- COILIX-00016 korzysta z `TaskExecutor`, `TaskScheduler` i faz zamykania z COILIX-00005 (fazy i `RetryPolicy` dodaje w kroku 1) oraz z `GenericType` z COILIX-00020. Zdarzenia są tylko w pamięci jednego procesu, a trwałe przetwarzanie, outbox i Kafka należą do COILIX-00026. `RetryPolicy` współdzieli z COILIX-00026.
- COILIX-00018 wymaga pierwszego wydania z COILIX-00009.
- COILIX-00020 korzysta z zamykania kontekstu z COILIX-00004 (finalizery zasobów), z modułów z COILIX-00010, z zasobów wykonania z COILIX-00005 (albo dodaje minimalne) i z testkitu z COILIX-00013. Pełne typy w definicjach beanów i `ContextPlan` zmieniają API rdzenia, więc powinny trafić przed `core-v0.1.0`. Daje `IORuntime` modułom `processing-cats-effect`, `web-cats-effect` i `pekko-cats-effect`.
- COILIX-00021 uzupełnia ręczny przegląd z `docs/legal/spring-similarity.md` (COILIX-00006). Warto go zrobić przed pierwszym wydaniem z COILIX-00009.
- COILIX-00022 rozszerza `ReflectiveConfigBinder` z COILIX-00003. Mapowanie kolumn czeka na specyfikację modułu `data`, a rejestr rozszerzany przez `ServiceLoader` trafia do COILIX-00010.
- COILIX-00023 korzysta z `CoilixModule` z COILIX-00010, typów z COILIX-00022, zdrowia z COILIX-00030 i modelu autoryzacji z COILIX-00040, więc idzie po COILIX-00040.
- COILIX-00024 dostarcza `BodyReader`/`BodyWriter` dla JSON do COILIX-00023 i opis typu, z którego korzysta COILIX-00025.
- COILIX-00025 wymaga COILIX-00023 (endpointy i filtry `web`) i COILIX-00024 (opis typu). Szkielet CQRS nie zależy od warstwy danych z COILIX-00049.
- COILIX-00045 rozszerza szkielet CQRS z COILIX-00025 i wymaga strumieni i WebSocketu z kroku 3 COILIX-00023.
- COILIX-00046 idzie po COILIX-00025 (i COILIX-00045, jeśli jest gotowy); to jedyny wyjątek od demo w PR funkcji (ADR 0094).
- COILIX-00047 buduje klienta GraphQL na ogólnym kliencie HTTP w `web`; COILIX-00048 rozszerza endpoint z COILIX-00025.
- COILIX-00049 daje drugą warstwę CQRS na repozytoriach, dynamiczne zapytania i Relay dla COILIX-00025.
- COILIX-00026 korzysta z cyklu życia z COILIX-00004, `CoilixModule` z COILIX-00010, `TaskExecutor` z COILIX-00005 i tożsamości repliki z COILIX-00027 (operacje w całym klastrze po kroku 2 COILIX-00027). Zmiana w rdzeniu (`ComponentCollector`, ADR 0017) jest zrobiona. Konektory Kafka, SFTP i Elasticsearch to osobne taski po nim, a `processing-web` czeka na COILIX-00023.
- COILIX-00030 korzysta z `TaskExecutor`, `TaskScheduler` i fabryk wątków z COILIX-00005, z zamykania kontekstu z COILIX-00004 i z `EventPublisher` z COILIX-00016 (zdarzenia `HealthChanged`). Reakcje na `Degraded` dokładają COILIX-00026 (wstrzymanie procesorów) i COILIX-00023 (503 i endpointy zdrowia).
- COILIX-00040 i COILIX-00041 to moduły rdzenia (`11_security`, `10_cache`); COILIX-00042 korzysta z obu i implementuje `Authenticator` z COILIX-00040, więc `web` nie potrzebuje modułu integracyjnego z Keycloakiem.
- COILIX-00027 to moduł rdzenia bez zależności zewnętrznych. `ClusterCodec` trzeba uzgodnić z COILIX-00024, a `@Scheduled` z COILIX-00005 może z niego korzystać do zadań na jednej replice.
- COILIX-00028 zastępuje `checkForbiddenCalls` wartem i dodaje moduły narzędziowe poza numeracją modułów frameworka. Zmiana `Class[T]` na `ClassTag` w publicznym API (krok 3) i szkielet reguł migracyjnych (krok 8) powinny być przed wydaniem `core-v0.1.0` z COILIX-00009.
- COILIX-00032 zastępuje COILIX-00029 i część COILIX-00031 o tagless final. Jego krok 4 to krok 3 COILIX-00031 (`processing` na `IO`) ze źródłami na fs2, a moduły Kafki i `web` korzystają z COILIX-00023 i konektorów z COILIX-00026.

Plan wydań na podstawie tych tasków jest w [ROADMAP.md](../ROADMAP.md), a decyzje architektoniczne w [docs/adr](../docs/adr/README.md).

## Zasady

Każdy task realizujemy zgodnie z [CLAUDE.md](../CLAUDE.md): najpierw trait, jeden typ w pliku, brak `var` i `println`, testy munit dla każdej nowej klasy, `[T: ClassTag]` zamiast `Class[T]` w API.

Task prowadzi się według [procesu developmentu](../docs/process/development.md): własna gałąź `feature/COILIX-NNNNN-opis`, PR do `master`, definicja ukończenia. Po skończeniu zmień status w tabeli powyżej.

## Szablon taska

```markdown
# COILIX-NNNNN: Tytuł

## Cel
## Stan obecny
## Zakres
## Proponowany projekt
## Kryteria akceptacji
## Poza zakresem
## Ryzyka i otwarte pytania
```

Task, który wprowadza decyzję architektoniczną (publiczne API, struktura modułów, zależności, proces wydań), dodaje ADR w `docs/adr/` w tym samym PR.
