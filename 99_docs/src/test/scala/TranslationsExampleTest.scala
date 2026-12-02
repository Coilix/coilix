package com.example

import dev.coilix.config.ConfigError.orThrow
import dev.coilix.config.Environment
import dev.coilix.config.TypesafeConfigTree
import dev.coilix.config.YamlConfigFormat
import dev.coilix.i18n.I18nSettings
import java.nio.file.Paths

class TranslationsExampleTest extends munit.FunSuite {

  private val resources = Paths.get(sys.props.getOrElse("coilix.docs.resources", "99_docs/examples/next/resources"))

  test("the guide configuration supports English and Polish with the garage message files") {
    val url = resources.resolve("guides/translations/application.yaml").toUri.toURL
    assertEquals(
      I18nSettings.from(Environment.of(TypesafeConfigTree(YamlConfigFormat().parse(url).orThrow))),
      I18nSettings("en", List("pl"), List("garage/messages"))
    )
  }
}
