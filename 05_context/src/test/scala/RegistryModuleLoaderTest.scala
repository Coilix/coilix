package dev.coilix.context

import dev.coilix.common.registry.KeyBuilder
import dev.coilix.common.registry.Registry
import dev.coilix.common.registry.RegistryContext
import dev.coilix.config.ComponentProvider
import dev.coilix.context.modules.AuditModule
import dev.coilix.context.modules.BillingModule
import dev.coilix.context.modules.SampleModule
import dev.coilix.context.modules.SampleService
import munit.FunSuite

final class RegistryModuleLoaderTest extends FunSuite {

  test("loads the registered modules sorted by their names") {
    given ComponentProvider = ComponentProvider.builtIn
    val modules             = ModuleLoader.default.load()
    assertEquals(modules.map(_.key), List("audit", "billing", "sample"))
    assertEquals(modules.map(_.element), List(AuditModule, BillingModule, SampleModule))
    assertEquals(modules.flatMap(_.element.components), List(classOf[SampleService]))
  }

  test("names a module by its key in the registry") {
    assertEquals(CoilixModules.keyOf(SampleModule), Some("sample"))
  }

  test("skips a module disabled in the configuration") {
    given ComponentProvider = Providers.fromHocon("coilix.modules.sample.enabled = false")
    assertEquals(ModuleLoader.default.load().map(_.key), List("audit", "billing"))
  }

  test("keeps a module enabled explicitly in the configuration") {
    given ComponentProvider = Providers.fromHocon("coilix.modules.sample.enabled = true")
    assertEquals(ModuleLoader.default.load().map(_.key), List("audit", "billing", "sample"))
  }

  test("finds the modules of another registry") {
    val loader = RegistryModuleLoader(BillingOnly, ComponentProvider.builtIn.environment)
    assertEquals(loader.load().map(_.key), List("billing"))
  }

  private object BillingOnly extends Registry[CoilixModule](KeyBuilder.kebabCase("Module")) {
    override protected def loadFilter(context: RegistryContext): CoilixModule => Boolean =
      _ == BillingModule
  }
}
