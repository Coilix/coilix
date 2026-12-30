package dev.coilix.config

import dev.coilix.config.ConfigError.orThrow
import dev.coilix.config.enums.Channel
import dev.coilix.config.enums.Mode
import dev.coilix.config.enums.Plan
import dev.coilix.config.enums.Shape
import dev.coilix.config.fixture.Overrides
import dev.coilix.config.fixture.ServerSettings
import dev.coilix.config.valuetype.Coordinates
import dev.coilix.config.valuetype.Port
import dev.coilix.config.valuetype.Secret
import dev.coilix.config.valuetype.Tags
import munit.FunSuite

final class ReflectiveConfigBinderTypesTest extends FunSuite {
  private val binder = ConfigBinder.default

  private def bound(tree: ConfigTree, path: String, targetType: java.lang.reflect.Type): AnyRef =
    binder.bind(tree, path, targetType).orThrow

  private val serverTree = ConfigTrees.parse(
    """server {
      |  port = 8080
      |  mode = read-only
      |  api-key = s3cr3t
      |  modes = [Fast, Safe]
      |  tags = [blue, green]
      |}""".stripMargin
  )

  test("binds value types and enums inside a class") {
    assertEquals(
      bound(serverTree, "server", classOf[ServerSettings]),
      ServerSettings(Port(8080), Mode.ReadOnly, Secret("s3cr3t"), List(Mode.Fast, Mode.Safe), Tags(List("blue", "green")), None)
    )
  }

  test("binds a single value type and a single enum") {
    assertEquals(bound(serverTree, "server.port", classOf[Port]), Port(8080))
    assertEquals(bound(ConfigTrees.parse("plan = FREE"), "plan", classOf[Plan]), Plan.Basic)
  }

  test("binds a name no case of an open enum has to its @EnumOther case") {
    assertEquals(bound(ConfigTrees.parse("channel = sms"), "channel", classOf[Channel]), Channel.Sms)
    assertEquals(bound(ConfigTrees.parse("channel = pigeon"), "channel", classOf[Channel]), Channel.Other("pigeon"))
  }

  test("reports a value rejected by the value type with the path") {
    val error = intercept[ConfigurationException](bound(ConfigTrees.parse("port = 0"), "port", classOf[Port]))
    assertEquals(
      error.getMessage,
      List(
        "Cannot bind configuration 'port' to dev.coilix.config.valuetype.Port:",
        "Cannot create dev.coilix.config.valuetype.Port from '0': requirement failed: Port must be positive, but is 0"
      ).mkString(" ")
    )
  }

  test("reports an inner value of the wrong type") {
    intercept[ConfigurationException](bound(ConfigTrees.parse("port = eighty"), "port", classOf[Port]))
  }

  test("reports an unknown enum name with the path and the allowed names") {
    val error = intercept[ConfigurationException](bound(ConfigTrees.parse("mode = slow"), "mode", classOf[Mode]))
    assertEquals(
      error.getMessage,
      List(
        "Cannot bind configuration 'mode' to dev.coilix.config.enums.Mode:",
        "Unknown dev.coilix.config.enums.Mode 'slow', expected one of: Fast, Safe, read-only"
      ).mkString(" ")
    )
  }

  test("reports an invalid value type or enum definition with the path") {
    val tree = ConfigTrees.parse("value = 1")
    assert(intercept[ConfigurationException](bound(tree, "value", classOf[Coordinates])).getMessage.contains("'value'"))
    assert(intercept[ConfigurationException](bound(tree, "value", classOf[Shape])).getMessage.contains("'value'"))
  }

  test("reads text of types with a primitive type argument as HOCON literals, as from system properties") {
    val tree      = ConfigTrees
      .parse("")
      .withFallback(
        Map(
          "app.replicas"      -> "3",
          "app.enabled"       -> "true",
          "app.ratio"         -> "0.5",
          "app.shards.0"      -> "1",
          "app.shards.1"      -> "2",
          "app.name"          -> "7",
          "app.weights.brake" -> "40",
          "app.label"         -> "inspection"
        )
      )
    val overrides = bound(tree, "app", classOf[Overrides]) match {
      case found: Overrides => found
      case other => fail(s"Unexpected value: $other")
    }
    assertEquals(
      (overrides.replicas.map(_ + 1), overrides.enabled.map(!_), overrides.ratio.map(_ * 2), overrides.shards.sum),
      (Some(4), Some(false), Some(1.0), 3)
    )
    assertEquals(
      (overrides.name, overrides.weights.values.sum, overrides.label),
      (Some("7"), 40, Some("inspection"))
    )
  }

  test("reads an integer that does not fit an Int as a Long and keeps other text") {
    val tree = ConfigTrees.parse("").withFallback(Map("big" -> "5000000000", "word" -> "12a", "minus" -> "-3"))
    assertEquals(
      (bound(tree, "big", classOf[AnyRef]), bound(tree, "word", classOf[AnyRef]), bound(tree, "minus", classOf[AnyRef])),
      (java.lang.Long.valueOf(5000000000L), "12a", Integer.valueOf(-3))
    )
  }
}
