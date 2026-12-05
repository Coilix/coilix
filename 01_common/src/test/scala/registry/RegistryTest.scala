package dev.coilix.common
package registry

import cats.effect.IO
import dev.coilix.common.registry.garage.DoubledTools
import dev.coilix.common.registry.garage.Hammer
import dev.coilix.common.registry.garage.LiftedTools
import dev.coilix.common.registry.garage.LightTools
import dev.coilix.common.registry.garage.PowerDrill
import dev.coilix.common.registry.garage.StrictTools
import dev.coilix.common.registry.garage.Tools
import dev.coilix.common.registry.garage.ToolsWithHammer
import dev.coilix.common.registry.garage.Wrench
import munit.CatsEffectSuite

final class RegistryTest extends CatsEffectSuite {

  test("holds the annotated objects of its type, named by their class or by the annotation, sorted by key") {
    assertEquals(Tools.entries, List(RegistryEntry("drill", PowerDrill), RegistryEntry("wrench", Wrench)))
    assertEquals((Tools.get("drill"), Tools.keyOf(Wrench), Tools.contains("hammer")), (Some(PowerDrill), Some("wrench"), false))
  }

  test("adds declared elements and leaves out what its filter and the filter beans refuse") {
    for {
      _     <- ToolsWithHammer.init(TestRegistryContext(Map("garage.max-weight" -> "4")))
      light <- IO(ToolsWithHammer.keys)
      _     <- ToolsWithHammer.init(TestRegistryContext(filters = List(LightTools(2))))
      beans <- IO(ToolsWithHammer.keys)
    } yield assertEquals((light, beans), (List("hammer", "wrench"), List("wrench")))
  }

  test("refuses keys that do not match its pattern and keys used twice, with all errors at once") {
    for {
      strict  <- StrictTools.init(TestRegistryContext()).attempt
      doubled <- DoubledTools.init(TestRegistryContext()).attempt
    } yield {
      assertEquals(
        strict.left.toOption.collect { case error: RegistryException => error.errors },
        Some(List(RegistryError.InvalidKey("strictTools", "drill", "tool-[a-z]+", "dev.coilix.common.registry.garage.PowerDrill$")))
      )
      assertEquals(
        doubled.left.toOption.collect { case error: RegistryException => error.errors },
        Some(List(RegistryError.DuplicateKey(
          "doubledTools",
          "same",
          List("dev.coilix.common.registry.garage.Hammer$", "dev.coilix.common.registry.garage.Wrench$")
        )))
      )
    }
  }

  test("stops the initialization with the errors of its own check, shown as their reasons") {
    for {
      fits     <- LiftedTools.init(TestRegistryContext(Map("garage.lift-capacity" -> "5"))).attempt
      tooSmall <- LiftedTools.init(TestRegistryContext(Map("garage.lift-capacity" -> "1"))).attempt
    } yield {
      assertEquals(fits, Right(()))
      assertEquals(
        tooSmall.left.toOption.collect { case error: RegistryException => error.errors.map(_.text.default) },
        Some(List("The lift cannot hold drill", "The lift cannot hold wrench"))
      )
    }
  }

  test("throws when no element has the key") {
    intercept[RegistryException](Tools.getUnsafe("saw"))
  }

  test("builds keys from simple names") {
    assertEquals(KeyBuilder.kebabCase("Module").keyOf("KeycloakAdminModule"), "keycloak-admin")
    assertEquals(KeyBuilder.kebabCase().keyOf("WebGraphQL"), "web-graph-ql")
    assertEquals(KeyBuilder.lowerCamel.keyOf("RenamePaint"), "renamePaint")
    assertEquals(RegisteredObject("a.b.Outer$Inner$", None).simpleName, "Inner")
    assert(!KeyBuilder.lowerCamel.accepts("not-valid"))
  }

  test("initializes the registries of a phase through the registry of registries") {
    Registries.initPhase(RegistryPhase.Context, TestRegistryContext()).map(_ =>
      assert(Registries.keys.contains("tools"), Registries.keys)
    )
  }
}
