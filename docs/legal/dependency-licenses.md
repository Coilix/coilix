# Licencje zależności

Źródło: `sbt <moduł>/dependencyLicenseInfo` i sekcje `<licenses>` w POM-ach z cache Coursiera. Wersje odpowiadają `project/Dependencies.scala`.

## Audyt w buildzie

`sbt checkLicenses` (`project/LicenseAudit.scala`) sprawdza zależności `compile` i `runtime` każdego modułu i przerywa build, gdy któraś ma licencję spoza listy z sekcji [Obowiązki](#obowiązki) albo nie ma licencji w POM-ie. Zależność z kilkoma licencjami do wyboru, z których jedna jest dozwolona, trzeba dopisać do `chosenLicenses` w `LicenseAudit.scala` z wybraną licencją (teraz: reflections i javassist). Zależności `test` i `provided` nie są sprawdzane, bo nie trafiają do użytkowników.

## Zależności runtime publikowanych modułów

| Zależność | Wersja | Licencja | Używa | Zgodna z Apache-2.0 |
|---|---|---|---|---|
| `org.scala-lang:scala3-library_3` | 3.9.0 | Apache-2.0 | wszystkie moduły Scali | tak |
| `org.slf4j:slf4j-api` | 2.0.20 | MIT | moduły z `@Slf4s` | tak |
| `com.typesafe:config` | 1.4.9 | Apache-2.0 | `config` | tak |
| `org.snakeyaml:snakeyaml-engine` | 3.2 | Apache-2.0 | `config` | tak |
| `org.reflections:reflections` | 0.10.2 | WTFPL **lub** Apache-2.0 (do wyboru) | `context` | tak, korzystamy z Apache-2.0 |
| `org.javassist:javassist` (przez reflections) | 3.28.0-GA | MPL-1.1 **lub** LGPL-2.1 **lub** Apache-2.0 (do wyboru) | `context` | tak, korzystamy z Apache-2.0 |
| `com.google.code.findbugs:jsr305` (przez reflections) | 3.0.2 | Apache-2.0 | `context` | tak |
| `org.typelevel:cats-effect_3`, `cats-effect-kernel_3`, `cats-effect-std_3` | 3.7.1 | Apache-2.0 | `common`, `concurrency` | tak |
| `org.typelevel:cats-core_3`, `cats-kernel_3` (przez cats-effect) | 2.13.0 | MIT | `concurrency` | tak |
| `co.fs2:fs2-core_3` | 3.16.0 | MIT | `concurrency`, `kafka` | tak |
| `org.scodec:scodec-bits_3` (przez fs2-core) | 1.2.5 | BSD-3-Clause | `concurrency` | tak |
| `org.slf4j:jul-to-slf4j`, `jcl-over-slf4j` | 2.0.20 | MIT, Apache-2.0 | `logging` | tak |
| `org.apache.logging.log4j:log4j-to-slf4j`, `log4j-api` | 2.26.1 | Apache-2.0 | `logging` | tak |
| `org.http4s:http4s-ember-server_3`, `http4s-ember-core_3`, `http4s-server_3`, `http4s-core_3`, `http4s-dsl_3` | 0.23.39 | Apache-2.0 | `web` | tak |
| `org.http4s:http4s-crypto_3` (przez http4s) | 0.2.5 | Apache-2.0 | `web` | tak |
| `co.fs2:fs2-io_3` (przez http4s) | 3.16.0 | MIT | `web` | tak |
| `com.comcast:ip4s-core_3` (przez http4s) | 3.8.0 | Apache-2.0 | `web` | tak |
| `org.typelevel:log4cats-core_3`, `case-insensitive_3`, `vault_3`, `literally_3` (przez http4s) | 2.8.0, 1.5.0, 3.7.0, 1.2.0 | Apache-2.0 | `web` | tak |
| `org.typelevel:keypool_3` (przez http4s) | 0.4.11 | MIT | `web` | tak |
| `com.twitter:hpack` (przez http4s) | 1.0.2 | Apache-2.0 | `web` | tak |
| `io.opentelemetry:opentelemetry-api`, `opentelemetry-context`, `opentelemetry-common` | 1.68.0 | Apache-2.0 | `metrics` | tak |
| `io.opentelemetry:opentelemetry-sdk`, `opentelemetry-sdk-common`, `opentelemetry-sdk-metrics`, `opentelemetry-sdk-trace`, `opentelemetry-sdk-logs` | 1.68.0 | Apache-2.0 | `opentelemetry` | tak |
| `io.opentelemetry:opentelemetry-exporter-otlp`, `opentelemetry-exporter-otlp-common`, `opentelemetry-exporter-common`, `opentelemetry-exporter-sender-jdk` | 1.68.0 | Apache-2.0 | `opentelemetry` | tak |
| `com.nimbusds:nimbus-jose-jwt` | 10.11 | Apache-2.0 | `keycloak` | tak |
| `org.http4s:http4s-ember-client_3`, `http4s-client_3` | 0.23.39 | Apache-2.0 | `keycloak`, `elasticsearch` | tak |
| `org.typelevel:keypool_3` (przez http4s-ember-client) | 0.4.12 | MIT | `keycloak`, `elasticsearch` | tak |
| `com.github.ben-manes.caffeine:caffeine` | 3.3.1 | Apache-2.0 | `cache` | tak |
| `org.jspecify:jspecify`, `com.google.errorprone:error_prone_annotations` (przez caffeine) | 1.0.1, 2.50.0 | Apache-2.0 | `cache` | tak |
| `io.circe:circe-core_3`, `circe-numbers_3` | 0.14.17 | Apache-2.0 | `json` | tak |
| `io.circe:circe-jawn_3` | 0.14.17 | Apache-2.0 | `web-circe`, `keycloak-admin` | tak |
| `org.typelevel:jawn-parser_3` (przez circe-jawn) | 1.8.0 | MIT | `web-circe`, `keycloak-admin` | tak |
| `org.sangria-graphql:sangria_3`, `sangria-core_3`, `sangria-derivation_3`, `sangria-ast_3`, `sangria-parser_3` | 4.2.19 | Apache-2.0 | `graphql` | tak |
| `org.sangria-graphql:sangria-circe_3` | 1.3.2 | Apache-2.0 | `graphql` | tak |
| `org.sangria-graphql:sangria-marshalling-api_3`, `sangria-streaming-api_3`, `macro-visit_3` (przez sangria) | 1.0.8, 1.0.3, 0.2.0 | Apache-2.0 | `graphql` | tak |
| `org.parboiled:parboiled_3` (przez sangria-parser) | 2.5.1 | Apache-2.0 | `graphql` | tak |
| `com.github.fd4s:fs2-kafka_3` | 3.9.1 | Apache-2.0 | `kafka` | tak |
| `org.apache.kafka:kafka-clients` (przez fs2-kafka) | 3.9.1 | Apache-2.0 | `kafka` | tak |
| `com.github.luben:zstd-jni` (przez kafka-clients) | 1.5.6-4 | BSD-2-Clause | `kafka` | tak |
| `org.lz4:lz4-java` (przez kafka-clients) | 1.8.0 | Apache-2.0 | `kafka` | tak |
| `org.xerial.snappy:snappy-java` (przez kafka-clients) | 1.1.10.5 | Apache-2.0 | `kafka` | tak |
| `nl.gn0s1s:elastic4s-client-http4s_3`, `elastic4s-json-circe_3` i pozostałe moduły elastic4s | 9.5.2 | Apache-2.0 | `elasticsearch` | tak |
| `tools.jackson.core:jackson-databind`, `jackson-core`, `jackson-module-scala_3`, `com.fasterxml.jackson.core:jackson-annotations` (przez elastic4s) | 3.3.0, 2.23 | Apache-2.0 | `elasticsearch` | tak |
| `org.testcontainers:testcontainers-elasticsearch`, `testcontainers` | 2.0.5 | MIT | `elasticsearch-testkit` | tak |
| `com.github.docker-java:docker-java-api`, `docker-java-transport`, `docker-java-transport-zerodep` (przez testcontainers) | 3.7.1 | Apache-2.0 | `elasticsearch-testkit` | tak |
| `net.java.dev.jna:jna` (przez testcontainers) | 5.18.1 | LGPL-2.1 **lub** Apache-2.0 (do wyboru) | `elasticsearch-testkit` | tak, korzystamy z Apache-2.0 |
| `org.apache.commons:commons-compress`, `commons-lang3`, `commons-codec`, `commons-io`, `org.jetbrains:annotations` (przez testcontainers) | 1.28.0, 3.18.0, 1.19.0, 2.20.0, 17.0.0 | Apache-2.0 | `elasticsearch-testkit` | tak |
| `org.rnorth.duct-tape:duct-tape` (przez testcontainers) | 1.0.8 | MIT | `elasticsearch-testkit` | tak |

`sbt dependencyLicenseInfo` pokazuje tylko pierwszą licencję z POM-a (dla javassist MPL 1.1, dla reflections WTFPL). Pełne listy z POM-ów potwierdzają, że obie biblioteki dają też Apache-2.0.

## Zależności pluginu kompilatora `@Slf4s` (`compiler-plugin`)

| Zależność | Licencja |
|---|---|
| `scala3-compiler_3`, `tasty-core_3`, `scala3-interfaces` | Apache-2.0 |
| `org.scala-sbt:compiler-interface`, `util-interface` | Apache-2.0 |
| `org.ow2.asm:*` | BSD-3-Clause |

`scala3-compiler` ma zakres `Provided`, bo dostarcza go kompilator użytkownika.

## Zależności testowe i narzędzia builda

Nie są dystrybuowane z naszymi artefaktami, więc nie nakładają obowiązków na użytkowników.

| Zależność | Licencja |
|---|---|
| `org.scalameta:munit` | Apache-2.0 |
| `org.typelevel:munit-cats-effect_3`, `cats-effect-testkit_3` (testy kodu w `IO`) | Apache-2.0 |
| `io.opentelemetry:opentelemetry-sdk-testing` (testy metryk) | Apache-2.0 |
| `com.github.dasniko:testcontainers-keycloak` (testy `keycloak` i `keycloak-admin`) | Apache-2.0 |
| `com.icegreen:greenmail` (testy `keycloak-admin`, serwer SMTP) | Apache-2.0 |
| `org.slf4j:slf4j-simple` (testy) | MIT |
| `org.apache.logging.log4j:log4j-slf4j2-impl`, `log4j-core`, `log4j-api` (testy `concurrency`, bo `slf4j-simple` ma MDC, które niczego nie przechowuje) | Apache-2.0 |
| `io.github.embeddedkafka:embedded-kafka_3` (testy `kafka` i `demo`, broker Kafki w JVM testu) | MIT |
| `org.apache.kafka:kafka_2.13`, `org.apache.zookeeper:zookeeper` (przez embedded-kafka) | Apache-2.0 |
| `org.wartremover:wartremover` (moduł narzędziowy `tools/warts`, niepublikowany) | Apache-2.0 |
| sbt, sbt-wartremover, sbt-scalafmt, sbt-ide-settings, sbt-scoverage, sbt-java-formatter, google-java-format | Apache-2.0 |

## Strona dokumentacji (`99_docs/website`)

Zależności npm (Docusaurus i jego zależności przechodnie) służą tylko do zbudowania statycznej strony `docs.coilix.dev`. Nie trafiają do artefaktów Coilix, więc nie nakładają obowiązków na użytkowników. Na stronę trafia tylko JavaScript i CSS wygenerowany przez Docusaurusa (MIT) i React (MIT).

`npm run check` (`scripts/check-licenses.mjs`) sprawdza licencję każdego pakietu z `package-lock.json` i przerywa build, gdy któraś jest spoza `scripts/allowed-licenses.json`. Wyrażenie z `OR` przechodzi, gdy jedna z opcji jest dozwolona. Pakiet bez pola `license` dopisuje się do sekcji `packages` tego pliku z licencją sprawdzoną ręcznie w jego pliku licencji (teraz: `require-like`, MIT).

Dozwolone licencje narzędzi budowania strony to licencje z sekcji [Obowiązki](#obowiązki) oraz licencje permisywne typowe dla npm: ISC, 0BSD, MIT-0, BlueOak-1.0.0, CC0-1.0, CC-BY-4.0 (dane `caniuse-lite`) i Python-2.0 (`argparse`). GPL, AGPL i LGPL są zakazane tak samo jak w kodzie.

Stan na 2026-11-03: 1281 pakietów, większość na MIT.

Podatne wersje zależności przechodnich, których Docusaurus jeszcze nie podbił, nadpisuje sekcja `overrides` w `package.json` (teraz `serialize-javascript`, `tinypool`, `uuid`). Nadpisanie usuwa się, gdy Docusaurus sam wymaga poprawionej wersji.

## Obowiązki

- Publikujemy osobne jary bez wbudowanych cudzych klas (bez fat-jara i shadingu), więc nie musimy kopiować licencji ani plików `NOTICE` zależności. Użytkownik pobiera je z Maven Central z ich własnymi licencjami.
- Gdyby kiedyś powstała dystrybucja z zależnościami w środku (fat-jar demo, plugin z bibliotekami), musi zawierać licencje i `NOTICE` każdej z nich.
- Nowa zależność może mieć tylko licencję zgodną z Apache-2.0: Apache-2.0, MIT, BSD-2/3-Clause, EPL-2.0 (tylko jako zależność binarna), MPL-2.0 (tylko jako zależność binarna) albo licencję z opcją jednej z nich. Zakazane są GPL i AGPL oraz licencje bez opcji komercyjnej.

## Ryzyka techniczne

- **reflections 0.10.2** to ostatnie wydanie biblioteki (2021). Według repozytorium projekt nie jest aktywnie rozwijany, co trzeba potwierdzić. Licencyjnie nic się nie zmienia, ale w razie problemów z nowym JDK alternatywą jest ClassGraph (MIT).
- **jsr305** zawiera pakiet `javax.annotation`, który koliduje z innymi bibliotekami przy JPMS (split package). To problem techniczny, nie prawny.
