ThisBuild / organization                          := "dev.coilix"
ThisBuild / versionScheme                         := Some("early-semver")
ThisBuild / mimaFailOnNoPrevious                  := false
ThisBuild / coverageMinimumStmtTotal              := 90
ThisBuild / coverageMinimumBranchTotal            := 80
ThisBuild / coverageFailOnMinimum                 := true
ThisBuild / javafmtStyle                          := com.google.googlejavaformat.java.JavaFormatterOptions.Style.AOSP
ThisBuild / javafmtFormatterCompatibleJavaVersion := 17
ThisBuild / scalaVersion                          := "3.9.0"
// Read only by IntelliJ, which sets the package prefix of each module from it.
Global / excludeLintKeys += idePackagePrefix
ThisBuild / scalacOptions ++= Seq("-no-indent", "-old-syntax", "-deprecation", "-feature", "-unchecked", "-Werror")
ThisBuild / scalacOptions ++= javaOutputVersionOptions

ThisBuild / organizationName     := "Coilix"
ThisBuild / organizationHomepage := Some(uri("https://github.com/Coilix"))
ThisBuild / homepage             := Some(uri("https://github.com/Coilix/coilix"))
ThisBuild / licenses             := List(License.Apache2)
ThisBuild / startYear            := Some(2026)
ThisBuild / scmInfo              := Some(
  ScmInfo(
    uri("https://github.com/Coilix/coilix"),
    "scm:git:https://github.com/Coilix/coilix.git",
    "scm:git:git@github.com:Coilix/coilix.git"
  )
)
ThisBuild / developers           := List(
  Developer(
    "pawelwojcik7",
    "Paweł Wójcik",
    "79653195+pawelwojcik7@users.noreply.github.com",
    uri("https://github.com/pawelwojcik7")
  )
)

ReleaseGroups.buildSettings(Seq(
  ReleaseGroups.core,
  "web",
  "processing",
  "logging",
  "kafka",
  "json",
  "keycloak",
  "opentelemetry",
  "elasticsearch"
))

lazy val forbiddenWarts: Seq[wartremover.Wart] = Seq(
  Wart.Var,
  Wart.Null,
  Wart.Return,
  Wart.While,
  Wart.MutableDataStructures,
  Wart.OptionPartial,
  Wart.TryPartial,
  Wart.ScalaApp,
  Wart.AsInstanceOf
)

lazy val coilixWarts: Seq[wartremover.Wart] =
  Seq("ConsoleOutput", "StringConcatenation", "ClassParameterInApi").map(name => Wart.custom(s"dev.coilix.warts.$name"))

lazy val runtimeWarts: Seq[wartremover.Wart] = Seq(Wart.custom("dev.coilix.warts.ThreadPrimitives"))

lazy val javaRelease = "17"

lazy val javaOutputVersionOptions: Seq[String] = Seq("-java-output-version", javaRelease)

lazy val checkModuleLayers =
  taskKey[Unit]("Fails when the core depends on a feature module, or a feature module on one not listed for it")

lazy val checkLicenses = taskKey[Unit]("Fails when a compile or runtime dependency has a license outside the allowed list")

def legalFiles(converter: xsbti.FileConverter, root: File): Seq[(HashedVirtualFileRef, String)] =
  Seq("LICENSE", "NOTICE").map(name => converter.toVirtualFile((root / name).toPath) -> s"META-INF/$name")

def isSameSeries(previous: String, current: String): Boolean =
  VersionNumber(previous).numbers.take(2) == VersionNumber(current).numbers.take(2)

def compatibilityBaseline(previous: Option[String], current: String, module: ModuleID): Set[ModuleID] =
  previous.filter(isSameSeries(_, current)).map(module.withRevision).toSet

def moduleSettings(id: String): Seq[Setting[?]] =
  Seq(
    moduleName            := s"coilix-$id",
    mimaPreviousArtifacts := compatibilityBaseline(previousStableVersion.value, version.value, projectID.value),
    checkLicenses         := Def.uncached(LicenseAudit.check(update.value, organization.value, id)),
    Compile / packageBin / mappings ++= Def.uncached(legalFiles(fileConverter.value, (ThisBuild / baseDirectory).value)),
    Compile / packageSrc / mappings ++= Def.uncached(legalFiles(fileConverter.value, (ThisBuild / baseDirectory).value))
  )

lazy val unpublished: Seq[Setting[?]] =
  Seq(
    publish / skip        := true,
    mimaPreviousArtifacts := Set.empty
  )

def isCompilerPluginOption(option: String): Boolean =
  option.startsWith("-Xplugin") || option.startsWith("-P:")

def scaladocOptions(options: Seq[String], binaryVersion: String, projectVersion: String): Seq[String] =
  options.filterNot(isCompilerPluginOption) ++
    Seq("-project", "Coilix", "-project-version", projectVersion).filter(_ => binaryVersion == "3")

def javaModule(id: String, directory: String, packageName: String): Project =
  Project(id, file(directory)).settings(moduleSettings(id)).settings(
    idePackagePrefix                     := Some(packageName),
    crossPaths                           := false,
    autoScalaLibrary                     := false,
    javafmtOnCompile                     := !insideCI.value,
    javacOptions ++= Seq("-Xlint:all", "-Werror", "--release", javaRelease),
    Compile / doc / javacOptions         := Seq("-Xdoclint:all", "-Werror"),
    Compile / unmanagedSourceDirectories := Seq((Compile / javaSource).value),
    Test / unmanagedSourceDirectories    := Seq((Test / javaSource).value)
  )

def scalaModule(id: String, directory: String, packageName: String): Project =
  Project(id, file(directory)).settings(moduleSettings(id)).settings(
    idePackagePrefix                         := Some(packageName),
    Compile / unmanagedSourceDirectories     := Seq((Compile / scalaSource).value),
    Test / unmanagedSourceDirectories        := Seq((Test / scalaSource).value),
    libraryDependencies += Dependencies.munit % Test,
    scalafmtOnCompile                        := !insideCI.value,
    wartremoverErrors ++= forbiddenWarts     ++ coilixWarts,
    wartremover.WartRemover.dependsOnLocalProjectWarts(warts),
    Compile / doc / scalacOptions            := scaladocOptions(scalacOptions.value, scalaBinaryVersion.value, version.value)
  ).settings(if (id == "compiler-plugin") Nil else compilerPluginOptions)

lazy val compilerPluginOptions: Seq[Setting[?]] = Seq(
  scalacOptions ++= Seq(
    s"-Xplugin:${fileConverter.value.toPath((LocalProject("compiler-plugin") / Compile / packageBin).value)}",
    "-Xplugin-require:coilix"
  )
)

def slf4sModule(id: String, directory: String, packageName: String): Project =
  scalaModule(id, directory, packageName)
    .dependsOn(annotations)
    .settings(libraryDependencies ++= Seq(Dependencies.slf4jApi, Dependencies.slf4jSimple % Test))

lazy val warts = Project("warts", file("tools/warts"))
  .settings(unpublished)
  .settings(
    idePackagePrefix                     := Some("dev.coilix.warts"),
    Compile / unmanagedSourceDirectories := Seq((Compile / scalaSource).value),
    Test / unmanagedSourceDirectories    := Seq((Test / scalaSource).value),
    libraryDependencies ++= Seq(Dependencies.wartremover, Dependencies.munit % Test),
    scalafmtOnCompile                    := !insideCI.value,
    wartremoverErrors ++= forbiddenWarts,
    coverageEnabled                      := false,
    Compile / doc / scalacOptions        := scaladocOptions(scalacOptions.value, scalaBinaryVersion.value, version.value)
  )

lazy val coreGroup: Seq[Setting[?]] = ReleaseGroups.groupSettings(ReleaseGroups.core)

lazy val coreModules: Seq[Project] =
  Seq(
    common,
    annotations,
    coilixCompilerPlugin,
    config,
    context,
    concurrency,
    cluster,
    applicationEvents,
    diagnostics,
    cache,
    security,
    i18n,
    metrics,
    entity,
    boot,
    testkit
  )

/** The feature modules and integrations, each with the other features it may depend on, for checkModuleLayers. */
lazy val featureLayers: Seq[(Project, Seq[Project])] =
  Seq(
    web                   -> Nil,
    processingAnnotations -> Nil,
    processing            -> Seq(processingAnnotations),
    logging               -> Nil,
    kafka                 -> Nil,
    processingKafka       -> Seq(processing, processingAnnotations, kafka),
    json                  -> Nil,
    webCirce              -> Seq(web, json),
    graphql               -> Seq(json),
    keycloak              -> Nil,
    keycloakAdmin         -> Seq(keycloak, json),
    openTelemetry         -> Nil,
    elasticsearch         -> Seq(json),
    elasticsearchTestkit  -> Seq(elasticsearch, json)
  )

def featureGroup(id: String): Seq[Setting[?]] =
  ReleaseGroups.groupSettings(id) ++
    ReleaseGroups.featureSettings(coreModules.map(_ / moduleName).join, coreModules.map(_ / baseDirectory).join)

lazy val common = scalaModule("common", "01_common", "dev.coilix.common")
  .dependsOn(annotations)
  .settings(coreGroup)
  .settings(
    description := "Shared types and extensions for Coilix, with the logger in IO that @Slf4s adds as logF",
    libraryDependencies ++= Seq(
      Dependencies.catsEffect,
      Dependencies.slf4jApi,
      Dependencies.munitCatsEffect   % Test,
      Dependencies.catsEffectTestkit % Test
    )
  )

lazy val annotations = javaModule("annotations", "02_annotations", "dev[.]coilix[.]annotation")
  .settings(coreGroup)
  .settings(description := "Runtime annotations for Coilix components, configuration and logging")

lazy val coilixCompilerPlugin = scalaModule("compiler-plugin", "03_compiler_plugin", "dev.coilix.compiler")
  .dependsOn(common % Test)
  .settings(coreGroup)
  .settings(
    description                         :=
      "Scala 3 compiler plugin of Coilix: an SLF4J logger for classes annotated with @Slf4s and the list of objects annotated with @Registered",
    libraryDependencies ++= Seq(
      Dependencies.scalaCompiler(scalaVersion.value) % Provided,
      Dependencies.slf4jApi                          % Test
    ),
    Test / fork                         := true,
    coverageEnabled                     := false,
    Compile / packageBin / artifactPath :=
      fileConverter.value.toVirtualFile(((Compile / target).value / "coilix-compiler-plugin.jar").toPath)
  )

lazy val config = slf4sModule("config", "04_config", "dev.coilix.config")
  .dependsOn(common)
  .settings(coreGroup)
  .settings(
    description := "Configuration loading, binding and component overrides for Coilix",
    libraryDependencies ++= Seq(Dependencies.typesafeConfig, Dependencies.snakeyamlEngine, Dependencies.munitCatsEffect % Test)
  )

lazy val context = slf4sModule("context", "05_context", "dev.coilix.context")
  .dependsOn(config)
  .settings(coreGroup)
  .settings(
    description := "Coilix IoC container",
    libraryDependencies ++= Seq(Dependencies.reflections, Dependencies.munitCatsEffect % Test)
  )

lazy val concurrency = slf4sModule("concurrency", "06_concurrency", "dev.coilix.concurrency")
  .settings(Compile / compile / wartremoverErrors ++= runtimeWarts)
  .dependsOn(context)
  .settings(coreGroup)
  .settings(
    description              :=
      "The IORuntime of Coilix as the only compute pool, fs2, blocking executors, @Scheduled and @Async methods in IO and beans created in IO",
    libraryDependencies ~= (_.filterNot(_.name == "slf4j-simple")),
    libraryDependencies ++= Seq(Dependencies.catsEffect, Dependencies.fs2Core, Dependencies.munitCatsEffect % Test),
    libraryDependencies ++= Dependencies.log4jSlf4j.map(_ % Test),
    Test / parallelExecution := false
  )

lazy val cluster = slf4sModule("cluster", "07_cluster", "dev.coilix.cluster")
  .dependsOn(concurrency)
  .settings(coreGroup)
  .settings(
    description                                        :=
      "Replica identity, membership and typed calls between the replicas of Coilix applications that run as several replicas",
    libraryDependencies += Dependencies.munitCatsEffect % Test,
    Test / fork                                        := true
  )

lazy val applicationEvents = slf4sModule("events", "08_events", "dev.coilix.events")
  .settings(Compile / compile / wartremoverErrors ++= runtimeWarts)
  .dependsOn(concurrency)
  .settings(coreGroup)
  .settings(
    description                                        := "In-memory application events for Coilix, with synchronous and asynchronous listeners in IO",
    libraryDependencies += Dependencies.munitCatsEffect % Test,
    Test / fork                                        := true
  )

lazy val diagnostics = slf4sModule("diagnostics", "09_diagnostics", "dev.coilix.diagnostics")
  .settings(Compile / compile / wartremoverErrors ++= runtimeWarts)
  .dependsOn(applicationEvents)
  .settings(coreGroup)
  .settings(
    description                                        := "Health of Coilix applications and checks of their threads, such as deadlock detection",
    libraryDependencies += Dependencies.munitCatsEffect % Test,
    Test / fork                                        := true
  )

lazy val cache = slf4sModule("cache", "10_cache", "dev.coilix.cache")
  .settings(Compile / compile / wartremoverErrors ++= runtimeWarts)
  .dependsOn(concurrency, testkit % Test)
  .settings(coreGroup)
  .settings(
    description :=
      "Caches of Coilix on Caffeine in IO: loading each key once for concurrent callers, named settings from coilix.caches and the clock of cats-effect",
    libraryDependencies += Dependencies.caffeine,
    libraryDependencies ++= Seq(Dependencies.munitCatsEffect % Test, Dependencies.catsEffectTestkit % Test)
  )

lazy val web = slf4sModule("web", "21_web", "dev.coilix.web")
  .dependsOn(concurrency, diagnostics, security, i18n, metrics, testkit % Test)
  .settings(featureGroup("web"))
  .settings(
    description              :=
      "HTTP endpoints of Coilix on http4s and Ember: annotated trait contracts served by controllers, typed errors and a management port for health and metrics",
    libraryDependencies ++= Dependencies.http4s :+ (Dependencies.munitCatsEffect % Test),
    Test / fork              := true,
    Test / parallelExecution := false
  )

lazy val processingAnnotations =
  javaModule("processing-annotations", "26_processing_annotations", "dev[.]coilix[.]processing[.]annotation")
    .settings(featureGroup("processing"))
    .settings(description := "The @Processor annotation that marks background processors of Coilix")

lazy val processing = slf4sModule("processing", "27_processing", "dev.coilix.processing")
  .settings(Compile / compile / wartremoverErrors ++= runtimeWarts)
  .dependsOn(cluster, applicationEvents, diagnostics, metrics, processingAnnotations, testkit % Test)
  .settings(featureGroup("processing"))
  .settings(
    description                                        := "Background processors of Coilix, split into shards that run on the replicas of the application",
    libraryDependencies += Dependencies.munitCatsEffect % Test
  )

lazy val logging = slf4sModule("logging", "28_logging", "dev.coilix.logging")
  .dependsOn(context, testkit % Test)
  .settings(featureGroup("logging"))
  .settings(
    description                                        :=
      "Logging backend of Coilix: the SLF4J provider with levels by package from coilix.logging, changed at runtime, and one format for every library",
    libraryDependencies ~= (_.filterNot(_.name == "slf4j-simple")),
    libraryDependencies ++= Dependencies.loggingBridges,
    libraryDependencies += Dependencies.munitCatsEffect % Test,
    Test / fork                                        := true,
    Test / javaOptions += "-Dcats.effect.trackFiberContext=true",
    Test / parallelExecution                           := false
  )

lazy val kafka = slf4sModule("kafka", "29_kafka", "dev.coilix.kafka")
  .settings(Compile / compile / wartremoverErrors ++= runtimeWarts)
  .dependsOn(context, metrics, testkit % Test)
  .settings(featureGroup("kafka"))
  .settings(
    description              :=
      "Kafka for Coilix on fs2-kafka: named clients for several clusters, typed topics, publishing, consuming with batched commits and an admin client",
    libraryDependencies ++= Seq(Dependencies.fs2Kafka, Dependencies.fs2Core),
    libraryDependencies ++= Seq(Dependencies.munitCatsEffect % Test, Dependencies.embeddedKafka % Test),
    libraryDependencies ++= Dependencies.openTelemetrySdkTesting.map(_ % Test),
    Test / fork              := true,
    Test / parallelExecution := false
  )

lazy val processingKafka = slf4sModule("processing-kafka", "30_processing_kafka", "dev.coilix.processing.kafka")
  .settings(Compile / compile / wartremoverErrors ++= runtimeWarts)
  .dependsOn(processing, kafka, testkit % Test)
  .settings(featureGroup("kafka"))
  .settings(
    description              :=
      "Background processors of Coilix that read Kafka topics: the partitions are the slots of the shards, and a stopping shard commits what it read before its consumer closes",
    libraryDependencies ++= Seq(Dependencies.munitCatsEffect % Test, Dependencies.embeddedKafka % Test),
    Test / fork              := true,
    Test / parallelExecution := false
  )

lazy val json = scalaModule("json", "31_json", "dev.coilix.json")
  .dependsOn(config)
  .settings(featureGroup("json"))
  .settings(
    description := "JSON for Coilix on circe: handles derived by `derives JsonObject` with codecs of value types, enums and edits",
    libraryDependencies ++= Seq(Dependencies.circeCore, Dependencies.munitCatsEffect % Test)
  )

lazy val graphql = scalaModule("graphql", "38_graphql", "dev.coilix.graphql")
  .dependsOn(json)
  .settings(featureGroup("json"))
  .settings(
    description := "GraphQL types for Coilix on Sangria: handles derived by `derives InputObject` and `derives OutputObject`",
    libraryDependencies ++= Seq(Dependencies.sangria, Dependencies.sangriaCirce, Dependencies.munitCatsEffect % Test)
  )

lazy val keycloak = slf4sModule("keycloak", "33_keycloak", "dev.coilix.keycloak")
  .settings(Compile / compile / wartremoverErrors ++= runtimeWarts)
  .dependsOn(security, cache, metrics, testkit % Test)
  .settings(featureGroup("keycloak"))
  .settings(
    description              :=
      "Keycloak for Coilix: access tokens of several realms checked locally with the keys of each realm and turned into the principal of the security module",
    libraryDependencies ++= Seq(Dependencies.nimbusJoseJwt, Dependencies.http4sEmberClient),
    libraryDependencies ++= Seq(Dependencies.munitCatsEffect % Test, Dependencies.catsEffectTestkit % Test),
    libraryDependencies ++= Dependencies.keycloakContainer.map(_ % Test),
    Test / fork              := true,
    Test / parallelExecution := false
  )

lazy val keycloakAdmin = slf4sModule("keycloak-admin", "34_keycloak_admin", "dev.coilix.keycloak.admin")
  .settings(Compile / compile / wartremoverErrors ++= runtimeWarts)
  .dependsOn(keycloak, json, testkit % Test)
  .settings(featureGroup("keycloak"))
  .settings(
    description                                  :=
      "Admin REST API of Keycloak for Coilix: named clients with service tokens, typed requests and errors, users and roles of any realm",
    libraryDependencies += Dependencies.circeJawn,
    libraryDependencies ++= Seq(Dependencies.munitCatsEffect % Test, Dependencies.catsEffectTestkit % Test),
    libraryDependencies ++= Dependencies.keycloakContainer.map(_ % Test),
    libraryDependencies += Dependencies.greenMail % Test,
    Test / fork                                  := true,
    Test / parallelExecution                     := false
  )

lazy val openTelemetry = slf4sModule("opentelemetry", "35_opentelemetry", "dev.coilix.opentelemetry")
  .settings(Compile / compile / wartremoverErrors ++= runtimeWarts)
  .dependsOn(metrics, testkit % Test)
  .settings(featureGroup("opentelemetry"))
  .settings(
    description := "OpenTelemetry for Coilix: the metrics of the application in the Prometheus text format and sent over OTLP",
    libraryDependencies ++= Dependencies.openTelemetrySdk :+ (Dependencies.munitCatsEffect % Test)
  )

lazy val elasticsearch = slf4sModule("elasticsearch", "40_elasticsearch", "dev.coilix.elasticsearch")
  .settings(Compile / compile / wartremoverErrors ++= runtimeWarts)
  .dependsOn(entity, json, cache, cluster, metrics, testkit % Test)
  .settings(featureGroup("elasticsearch"))
  .settings(
    description                                               :=
      "Elasticsearch for Coilix: repositories of entities with revisions, cursors, streams and bulk writes, mappings derived from types, sequences, time partitions and caches of entities",
    libraryDependencies ++= Dependencies.elastic4s,
    libraryDependencies ++= Seq(Dependencies.munitCatsEffect % Test, Dependencies.catsEffectTestkit % Test),
    libraryDependencies += Dependencies.elasticsearchContainer % Test,
    libraryDependencies ++= Dependencies.openTelemetrySdkTesting.map(_ % Test),
    Test / javaOptions += s"-Dcoilix.test.elasticsearch-image=${Dependencies.elasticsearchImage}",
    Test / fork                                               := true,
    Test / parallelExecution                                  := false
  )

lazy val elasticsearchTestkit = scalaModule("elasticsearch-testkit", "41_elasticsearch_testkit", "dev.coilix.elasticsearch.testkit")
  .dependsOn(elasticsearch, testkit)
  .settings(featureGroup("elasticsearch"))
  .settings(
    description                                    :=
      "Test support for Coilix applications on Elasticsearch: one node in a container for the test JVM and indexes of its own for each test",
    libraryDependencies += Dependencies.elasticsearchContainer,
    libraryDependencies ++= Seq(Dependencies.munit % Provided, Dependencies.munitCatsEffect % Provided),
    libraryDependencies += Dependencies.slf4jSimple % Test,
    Test / javaOptions += s"-Dcoilix.test.elasticsearch-image=${Dependencies.elasticsearchImage}",
    Test / fork                                    := true,
    Test / parallelExecution                       := false
  )

lazy val webCirce = slf4sModule("web-circe", "32_web_circe", "dev.coilix.web.circe")
  .dependsOn(web, json, testkit % Test)
  .settings(featureGroup("web"))
  .settings(
    description              := "Bodies of Coilix HTTP endpoints as JSON, read and written by the handles of the JSON module",
    libraryDependencies ++= Seq(Dependencies.circeJawn, Dependencies.munitCatsEffect % Test),
    Test / fork              := true,
    Test / parallelExecution := false
  )

lazy val security = slf4sModule("security", "11_security", "dev.coilix.security")
  .dependsOn(context)
  .settings(coreGroup)
  .settings(
    description                                        :=
      "The authorization model of Coilix: principals, roles and permissions as code, access annotations and deny by default",
    libraryDependencies += Dependencies.munitCatsEffect % Test
  )

lazy val i18n = slf4sModule("i18n", "12_i18n", "dev.coilix.i18n")
  .settings(Compile / compile / wartremoverErrors ++= runtimeWarts)
  .dependsOn(concurrency)
  .settings(coreGroup)
  .settings(
    description                                        :=
      "Translations of Coilix: messages with a key and arguments shown in the languages of the application from message files on the classpath",
    libraryDependencies += Dependencies.munitCatsEffect % Test
  )

lazy val metrics = slf4sModule("metrics", "13_metrics", "dev.coilix.metrics")
  .settings(Compile / compile / wartremoverErrors ++= runtimeWarts)
  .dependsOn(concurrency, cache, testkit % Test)
  .settings(coreGroup)
  .settings(
    description :=
      "Metrics of Coilix on the OpenTelemetry API: counters, gauges and histograms in IO, statistics of the open caches, and warnings and a counter of names that no case of an open enum knows",
    libraryDependencies ++= Seq(Dependencies.openTelemetryApi, Dependencies.munitCatsEffect % Test),
    libraryDependencies ++= Dependencies.openTelemetrySdkTesting.map(_ % Test)
  )

lazy val entity = slf4sModule("entity", "14_entity", "dev.coilix.entity")
  .settings(Compile / compile / wartremoverErrors ++= runtimeWarts)
  .dependsOn(concurrency, testkit % Test)
  .settings(coreGroup)
  .settings(
    description :=
      "Entities of Coilix: typed identifiers, stored documents with revisions and access, queries as data, pages and cursors, changes, sequences and time partitions, independent of the store",
    libraryDependencies ++= Seq(Dependencies.munitCatsEffect % Test, Dependencies.catsEffectTestkit % Test)
  )

lazy val boot = slf4sModule("boot", "15_boot", "dev.coilix.boot")
  .dependsOn(context, concurrency, applicationEvents, diagnostics)
  .settings(coreGroup)
  .settings(
    description                                        := "Application startup for Coilix",
    libraryDependencies += Dependencies.munitCatsEffect % Test,
    Test / parallelExecution                           := false
  )

lazy val testkit = slf4sModule("testkit", "16_testkit", "dev.coilix.testkit")
  .dependsOn(boot)
  .settings(coreGroup)
  .settings(
    description              :=
      "Test support for Coilix applications: test contexts with properties, profiles and replaced beans, used directly or in IO",
    libraryDependencies ++= Seq(Dependencies.munit % Provided, Dependencies.munitCatsEffect % Provided),
    Test / parallelExecution := false
  )

lazy val demo = slf4sModule("demo", "90_demo", "dev.coilix.demo")
  .dependsOn(
    boot,
    cluster,
    cache,
    security,
    i18n,
    web,
    processing,
    logging,
    kafka,
    processingKafka,
    json,
    graphql,
    elasticsearch,
    webCirce,
    keycloak,
    keycloakAdmin,
    openTelemetry,
    testkit % Test
  )
  .settings(unpublished)
  .settings(
    coverageEnabled          := false,
    libraryDependencies ~= (_.filterNot(_.name == "slf4j-simple")),
    libraryDependencies ++= Seq(Dependencies.munitCatsEffect % Test, Dependencies.embeddedKafka % Test),
    Test / fork              := true,
    Test / parallelExecution := false,
    run / fork               := true,
    run / javaOptions += "-XX:+ExitOnOutOfMemoryError",
    Test / javaOptions ++= Seq(
      "-Dcats.effect.trackFiberContext=true",
      "-Dcoilix.web.host=127.0.0.1",
      "-Dcoilix.web.port=0",
      "-Dcoilix.web.management.host=127.0.0.1",
      "-Dcoilix.web.management.port=0"
    ),
    run / outputStrategy     := Some(StdoutOutput)
  )

lazy val apiSite =
  taskKey[File]("Builds the combined Scaladoc of the published modules with the Javadoc of the annotations next to it")

def documentationLine(version: String): String =
  if (version.contains("SNAPSHOT") || version.contains("+")) "next" else VersionNumber(version).numbers.take(2).mkString(".")

def javadocMapping(line: String): String =
  s"-external-mappings:dev[.]coilix[.]annotation.*::javadoc::https://docs.coilix.dev/api/$line/javadoc/"

lazy val docs = slf4sModule("docs", "99_docs", "com.example")
  .dependsOn(
    boot,
    cluster,
    cache,
    security,
    i18n,
    web,
    processing,
    logging,
    kafka,
    processingKafka,
    json,
    graphql,
    elasticsearch,
    webCirce,
    keycloak,
    keycloakAdmin,
    openTelemetry,
    testkit              % Test,
    elasticsearchTestkit % Test
  )
  .settings(unpublished)
  .settings(
    description                            := "Compiled examples and the combined API documentation of the Coilix documentation site",
    coverageEnabled                        := false,
    Compile / unmanagedSourceDirectories   := Seq(baseDirectory.value / "examples" / "next" / "scala"),
    Compile / unmanagedResourceDirectories := Seq(baseDirectory.value / "examples" / "next" / "resources"),
    libraryDependencies ++= Seq(Dependencies.munitCatsEffect % Test, Dependencies.catsEffectTestkit % Test),
    Test / unmanagedSourceDirectories += baseDirectory.value / "examples" / "next" / "test",
    libraryDependencies ~= (_.filterNot(_.name == "slf4j-simple")),
    run / fork                             := true,
    run / outputStrategy                   := Some(StdoutOutput),
    Test / fork                            := true,
    Test / parallelExecution               := false,
    Test / javaOptions += s"-Dcoilix.docs.resources=${baseDirectory.value / "examples" / "next" / "resources"}",
    Test / javaOptions ++= Seq("-Dcoilix.web.enabled=false", "-Dcoilix.web.management.enabled=false"),
    Test / javaOptions += "-Dcats.effect.trackFiberContext=true",
    Compile / doc / tastyFiles             := Def.uncached(
      Seq(
        (common / Compile / tastyFiles).value,
        (coilixCompilerPlugin / Compile / tastyFiles).value,
        (config / Compile / tastyFiles).value,
        (context / Compile / tastyFiles).value,
        (concurrency / Compile / tastyFiles).value,
        (cluster / Compile / tastyFiles).value,
        (applicationEvents / Compile / tastyFiles).value,
        (diagnostics / Compile / tastyFiles).value,
        (cache / Compile / tastyFiles).value,
        (security / Compile / tastyFiles).value,
        (i18n / Compile / tastyFiles).value,
        (metrics / Compile / tastyFiles).value,
        (entity / Compile / tastyFiles).value,
        (boot / Compile / tastyFiles).value,
        (testkit / Compile / tastyFiles).value,
        (web / Compile / tastyFiles).value,
        (processing / Compile / tastyFiles).value,
        (logging / Compile / tastyFiles).value,
        (kafka / Compile / tastyFiles).value,
        (processingKafka / Compile / tastyFiles).value,
        (json / Compile / tastyFiles).value,
        (graphql / Compile / tastyFiles).value,
        (elasticsearch / Compile / tastyFiles).value,
        (elasticsearchTestkit / Compile / tastyFiles).value,
        (webCirce / Compile / tastyFiles).value,
        (keycloak / Compile / tastyFiles).value,
        (keycloakAdmin / Compile / tastyFiles).value,
        (openTelemetry / Compile / tastyFiles).value
      ).flatten
    ),
    Compile / doc / dependencyClasspath ++= (coilixCompilerPlugin / Compile / dependencyClasspath).value,
    Compile / doc / dependencyClasspath ++= (testkit / Compile / dependencyClasspath).value,
    Compile / doc / dependencyClasspath ++= (elasticsearchTestkit / Compile / dependencyClasspath).value,
    Compile / doc / scalacOptions += javadocMapping(documentationLine(version.value)),
    apiSite                                := Def.uncached(
      ApiSite.assemble(
        (Compile / doc).value,
        (annotations / Compile / doc).value,
        target.value / "api-site"
      )
    )
  )

lazy val modules: Seq[ProjectReference] =
  Seq[ProjectReference](
    common,
    annotations,
    coilixCompilerPlugin,
    config,
    context,
    concurrency,
    cluster,
    applicationEvents,
    diagnostics,
    cache,
    security,
    i18n,
    metrics,
    entity,
    web,
    processingAnnotations,
    processing,
    logging,
    kafka,
    processingKafka,
    json,
    graphql,
    elasticsearch,
    elasticsearchTestkit,
    webCirce,
    keycloak,
    keycloakAdmin,
    openTelemetry,
    boot,
    testkit,
    demo,
    docs
  )

lazy val root = (project in file("."))
  .aggregate((modules :+ (warts: ProjectReference)) *)
  .settings(
    name              := "coilix",
    publish / skip    := true,
    checkModuleLayers := Def.uncached(
      ModuleLayers.check(
        buildDependencies.value,
        coreModules.map(_.id),
        featureLayers.map { case (feature, others) => feature.id -> others.map(_.id).toSet }.toMap,
        Set("root", demo.id, docs.id, warts.id)
      )
    ),
    Compile / compile := Def.uncached((Compile / compile).dependsOn(checkModuleLayers).value)
  )

addCommandAlias(
  "checkFormat",
  "; scalafmtCheckAll ; scalafmtSbtCheck ; javafmtCheckAll"
)

addCommandAlias(
  "testCoverage",
  "; clean ; coverage ; testFull ; coverageAggregate ; coverageOff"
)

lazy val messageCatalogModules: Seq[(String, String)] = Seq(
  "common"         -> "01_common",
  "config"         -> "04_config",
  "context"        -> "05_context",
  "cluster"        -> "07_cluster",
  "events"         -> "08_events",
  "security"       -> "11_security",
  "entity"         -> "14_entity",
  "elasticsearch"  -> "40_elasticsearch",
  "boot"           -> "15_boot",
  "processing"     -> "27_processing",
  "web"            -> "21_web",
  "keycloak-admin" -> "34_keycloak_admin"
)

def generateMessagesOf(module: String, arguments: String): String =
  s" ; $module/runMain dev.coilix.common.i18n.MessageFilesGenerator $arguments"

def catalogArguments(module: String, directory: String): String =
  s"$directory/src/main/resources coilix/messages dev.coilix.${module.replace('-', '.')} pl"

// Writes the message files of the modules and the demo from their message catalogs (MessageFilesGenerator).
addCommandAlias(
  "generateMessages",
  (messageCatalogModules.map((module, directory) => generateMessagesOf(module, catalogArguments(module, directory))) :+
    generateMessagesOf("demo", "90_demo/src/main/resources messages dev.coilix.demo pl en")).mkString
)
