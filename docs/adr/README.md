# Decyzje architektoniczne (ADR)

Krótkie zapisy decyzji, które trudno odwrócić: kontekst, decyzja i konsekwencje. Format według [Michaela Nygarda](https://cognitect.com/blog/2011/11/15/documenting-architecture-decisions).

Decyzje 0002–0007 zapadły przed wprowadzeniem ADR i zostały zapisane wstecz 2026-10-30 na podstawie kodu, tasków i dokumentów w `docs/`.

| Nr | Decyzja | Status |
|---|---|---|
| [0001](0001-record-architecture-decisions.md) | Zapisywanie decyzji jako ADR | przyjęta |
| [0002](0002-runtime-reflection-and-java-annotations.md) | Refleksja w runtime i adnotacje w Javie | przyjęta |
| [0003](0003-replaceable-framework-components.md) | Komponenty frameworka podmieniane w configu | przyjęta |
| [0004](0004-immutable-context-and-constructor-injection.md) | Niemutowalny kontekst i wstrzykiwanie przez konstruktor | przyjęta |
| [0005](0005-slf4s-compiler-plugin.md) | Logger `@Slf4s` przez plugin kompilatora | przyjęta, punkt o pluginie IntelliJ zastąpiony przez 0014 |
| [0006](0006-scala-lts-and-jdk-baseline.md) | Scala z linii LTS i JDK 17 dla publikowanych modułów | przyjęta |
| [0007](0007-apache-license-and-dco.md) | Apache-2.0 i DCO zamiast CLA | przyjęta |
| [0008](0008-squash-merge.md) | Scalanie przez squash, jeden PR to jedna zmiana | przyjęta |
| [0009](0009-dev-coilix-namespace.md) | Przestrzeń nazw `dev.coilix` | przyjęta |
| [0010](0010-docusaurus-documentation-site.md) | Strona dokumentacji w Docusaurusie pod `docs.coilix.dev` | przyjęta, punkty 4, 5 i 7 zastąpione przez 0011 |
| [0011](0011-release-groups-and-changelog-files.md) | Grupy wydań, changelog w plikach i publikacja przy tagu | przyjęta, grupa `intellij` zastąpiona przez 0014 |
| [0012](0012-value-types-and-enums-by-annotations.md) | Typy wartości i enumy przez adnotacje | przyjęta, punkt o kodzie naruszeń zastąpiony przez 0013 |
| [0013](0013-compile-time-checked-violations.md) | Naruszenia walidacji sprawdzane w czasie kompilacji | proponowana |
| [0014](0014-intellij-plugin-in-separate-repository.md) | Plugin IntelliJ w osobnym repozytorium | przyjęta |
| [0015](0015-http-and-serialization-by-macros-and-givens.md) | HTTP i serializacja przez makra i givens | proponowana, szkic |
| [0016](0016-testkit-module.md) | Moduł testkit w rdzeniu | proponowana |
| [0017](0017-components-collected-by-modules.md) | Komponenty zbierane przez moduły | proponowana |
| [0018](0018-module-directory-number-ranges.md) | Zakresy numerów katalogów modułów | proponowana |
| [0019](0019-effect-model-and-parameterized-bean-types.md) | Model efektów i beany rozróżniane po argumentach typów | proponowana |
| [0020](0020-concurrency-module.md) | Moduł `concurrency` z wykonawcą na wątkach wirtualnych | proponowana, częściowo zastąpiona przez 0028 |
| [0021](0021-cluster-replica-identity.md) | Moduł `cluster` i tożsamość repliki | proponowana |
| [0022](0022-definition-processors-and-async-proxies.md) | Procesory definicji z modułów i proxy dla `@Async` | proponowana |
| [0023](0023-ci-caching.md) | Cache i pomijanie kroków w CI bez pomijania testów | proponowana |
| [0024](0024-closing-phases-and-retry-policy.md) | Fazy zamykania kontekstu i wspólna polityka ponowień | proponowana, częściowo zastąpiona przez 0047 |
| [0025](0025-in-memory-application-events.md) | Lekkie zdarzenia aplikacji tylko w pamięci | proponowana |
| [0026](0026-framework-events-and-testkit.md) | Zdarzenia frameworka i zdarzenia w testkicie | proponowana |
| [0027](0027-fatal-errors-shut-down.md) | Błąd fatalny wyłącza aplikację | proponowana |
| [0028](0028-one-compute-pool.md) | Jedna pula obliczeniowa i osobny wykonawca blokujący | proponowana |
| [0029](0029-context-propagation.md) | Przekazywanie kontekstu wątku do zadań | proponowana |
| [0030](0030-prototype-and-lazy-beans.md) | Beany prototype i leniwe w niemutowalnym rejestrze | proponowana |
| [0031](0031-cats-effect-runtime.md) | Runtime cats-effect jako jedyna pula obliczeniowa | proponowana |
| [0032](0032-effectful-beans.md) | Beany z IO i Resource przez interpreter planu z modułu | proponowana, uzupełniona przez 0049 |
| [0033](0033-effectful-lifecycle-and-runners.md) | Cykl życia i runnery w IO | proponowana |
| [0034](0034-coilix-io-app.md) | CoilixIOApp z runtime'em IOApp jako beanem | proponowana |
| [0035](0035-testkit-cats-effect.md) | Moduł testkit-cats-effect | proponowana |
| [0036](0036-pekko-module.md) | Moduł pekko z ActorSystem na pulach Coilix | zastąpiona przez 0043 |
| [0037](0037-background-processors.md) | Procesory tła z shardami, nadzorem i jednym menedżerem | proponowana, styl, silnik i wątek menedżera zastąpione przez 0044 |
| [0038](0038-custom-warts.md) | Własne warty w module narzędziowym `tools/warts` | proponowana |
| [0039](0039-deadlocks-of-virtual-threads.md) | Wykrywanie zakleszczeń przy wątkach wirtualnych | proponowana |
| [0040](0040-diagnostics-module.md) | Moduł rdzenia diagnostics: zdrowie aplikacji i kontrole wątków | proponowana |
| [0042](0042-effectful-runtime.md) | Runtime Coilix na IO, komponenty aplikacji w tagless final | proponowana, część o tagless final zastąpiona przez 0043 |
| [0043](0043-io-resource-fs2.md) | Coilix na IO, Resource i fs2, bez Pekko i bez tagless final | proponowana |
| [0044](0044-processors-on-io.md) | Procesory tła na IO i fiberach | proponowana |
| [0045](0045-single-io-entry-point.md) | Jeden punkt wejścia aplikacji: CoilixIOApp | proponowana |
| [0046](0046-logging.md) | Logowanie: logF z @Slf4s i własny backend SLF4J | proponowana |
| [0047](0047-lifecycle-listeners-in-io.md) | Słuchacze cyklu życia kontekstu w IO | proponowana |
| [0048](0048-stream-processors-with-draining.md) | Procesory strumieniowe z opróżnianiem | proponowana |
| [0049](0049-context-in-resource-without-unsafe-run.md) | Kontekst w `Resource`, runnery w `IO`, jedna granica synchroniczna | proponowana |
| [0050](0050-typed-startup-errors.md) | Błędy typowane w `EitherT`, decyzja o rzuceniu w warstwie wyższej | proponowana |
| [0051](0051-typed-configuration-errors.md) | Błędy typowane konfiguracji | proponowana |
| [0052](0052-typed-processing-errors.md) | Błędy typowane procesorów tła i ustawień logowania | proponowana |
| [0053](0053-typed-event-errors.md) | Błędy typowane zdarzeń | proponowana |
| [0054](0054-fiber-mdc.md) | MDC fibera na `IOLocal` | proponowana |
| [0055](0055-events-in-io.md) | Szyna zdarzeń na `IO` | proponowana |
| [0056](0056-scheduled-on-fibers.md) | `@Scheduled` na fiberach, bez `TaskScheduler` | proponowana |
| [0057](0057-async-in-io.md) | `@Async` w `IO` | proponowana |
| [0058](0058-diagnostics-in-io.md) | Diagnostyka w `IO` | proponowana |
| [0059](0059-kafka-module.md) | Moduł Kafki z nazwanymi klientami | proponowana |
| [0060](0060-kafka-processors.md) | Procesory czytające Kafkę, partycje jako sloty | proponowana |
| [0061](0061-kafka-removed-offsets.md) | Offsety usunięte przez retencję w module Kafki | proponowana |
| [0062](0062-resource-io-and-service-lifecycle.md) | Alias `ResourceIO` i `ServiceLifecycle` | proponowana |
| [0063](0063-shard-statistics-and-processor-events.md) | Statystyki shardów i zdarzenia procesorów | proponowana |
| [0064](0064-calls-between-replicas.md) | Wywołania między replikami | proponowana |
| [0065](0065-protobuf-codec.md) | Kodek protobuf w rdzeniu | proponowana |
| [0066](0066-processor-groups-without-resharding.md) | Grupy procesorów bez dynamicznego reshardingu | proponowana |
| [0067](0067-element-failure-handling.md) | Obsługa błędów pojedynczych elementów procesorów | proponowana |
| [0068](0068-error-classes-and-configured-failure-rules.md) | Klasy błędów i reguły obsługi błędów z configu | proponowana |
| [0069](0069-concurrency-and-batch-processors.md) | Współbieżność w shardzie i procesory paczkowe | proponowana |
| [0070](0070-stateful-processors.md) | Procesory stanowe | proponowana |
| [0071](0071-pause-resume-and-processing-health.md) | Wstrzymanie shardów i zdrowie procesorów | proponowana |
| [0072](0072-web-security-cache-and-json-design.md) | Projekt modułów web, security, cache i JSON | proponowana |
| [0073](0073-authorization-model-in-core.md) | Model autoryzacji w rdzeniu | proponowana, częściowo zastąpiona przez 0098 |
| [0074](0074-web-module-skeleton.md) | Szkielet modułu web | proponowana |
| [0075](0075-json-handles.md) | Uchwyty JSON i most do HTTP | proponowana |
| [0076](0076-cache-module.md) | Moduł cache w rdzeniu | proponowana |
| [0077](0077-keycloak-tokens.md) | Moduł keycloak: lokalna walidacja tokenów i plan klienta Admin API | proponowana |
| [0078](0078-keycloak-admin-client.md) | Klient Admin API Keycloaka (`keycloak-admin`) | proponowana |
| [0079](0079-keycloak-groups-realms-either-io.md) | Grupy i realmy w kliencie Admin API oraz alias `EitherIO` | proponowana |
| [0080](0080-keycloak-clients.md) | Klienci i zakresy klientów w kliencie Admin API | proponowana |
| [0081](0081-keycloak-identity-providers-flows.md) | Dostawcy tożsamości, przepływy uwierzytelniania i wymagane akcje w kliencie Admin API | proponowana |
| [0082](0082-keycloak-federation-profile.md) | Komponenty, federacja użytkowników, profil użytkownika, wykrywanie ataków i informacje o serwerze w kliencie Admin API | proponowana |
| [0083](0083-keycloak-authorization-services.md) | Usługi autoryzacji klientów w kliencie Admin API | proponowana |
| [0084](0084-keycloak-organizations.md) | Organizacje w kliencie Admin API i ciała formularzy | proponowana |
| [0085](0085-keycloak-remaining-admin-operations.md) | Pozostałe operacje Admin API, ciała multipart i odpowiedzi binarne | proponowana |
| [0086](0086-keycloak-workflows.md) | Workflows w kliencie Admin API i odpowiedzi w JSON | proponowana |
| [0087](0087-keycloak-lightweight-token-introspection.md) | Introspekcja lekkich tokenów Keycloaka | proponowana |
| [0088](0088-translations-module.md) | Komunikaty z kluczem i moduł tłumaczeń w rdzeniu | proponowana |
| [0089](0089-translatable-errors.md) | Katalogi komunikatów, generator plików tłumaczeń i błędy Coilix z kluczami | proponowana |
| [0090](0090-cacheable-methods.md) | `@Cacheable` i `@CacheEvict` przez proxy traitu | proponowana |
| [0091](0091-open-enums.md) | Otwarte enumy i enumy zamiast tekstu o stałym zbiorze wartości | proponowana |
| [0092](0092-metrics-opentelemetry.md) | Metryki na API OpenTelemetry i własny endpoint Prometheusa | proponowana |
| [0093](0093-json-shape.md) | Opis kształtu (`Shape`) czytany makrem i dyskryminator typów zamkniętych | proponowana |
| [0095](0095-registries.md) | Rejestry obiektów z `@Registered` i plugin `coilix-compiler-plugin` | proponowana |
| [0097](0097-graphql-handles.md) | Uchwyty typów GraphQL na derywacji Sangrii | proponowana |
| [0098](0098-provider-neutral-security.md) | Bezpieczeństwo niezależne od dostawcy tożsamości | proponowana |
| [0099](0099-authorization-on-user-type.md) | Decyzja o dostępie na typie użytkownika aplikacji | proponowana |
| [0100](0100-cache-metrics.md) | Metryki cache z rejestru otwartych cache | proponowana |
| [0101](0101-metric-filters-kafka-keycloak-metrics.md) | Wyłączanie metryk oraz metryki Kafki i Keycloaka | proponowana |
| [0102](0102-entities-and-elasticsearch.md) | Model encji w rdzeniu i repozytorium na Elasticsearch | proponowana |
| [0103](0103-routing-by-identifier-bucket.md) | Klucze identyfikatorów i routing po kubełku | proponowana |

## Nowa decyzja

1. Plik `NNNN-tytul-w-kebab-case.md` z kolejnym numerem, według szablonu niżej.
2. Status `proponowana` w PR, `przyjęta` po scaleniu.
3. Decyzji się nie edytuje. Zmiana kierunku to nowy ADR ze statusem `zastępuje NNNN`, a stary dostaje status `zastąpiona przez NNNN`.

```markdown
# NNNN: Tytuł

- Status: proponowana | przyjęta | zastąpiona przez NNNN
- Data: RRRR-MM-DD
- Task: COILIX-NNNNN

## Kontekst
## Decyzja
## Konsekwencje
```
