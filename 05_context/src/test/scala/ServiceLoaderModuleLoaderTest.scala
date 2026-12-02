package dev.coilix.context

import dev.coilix.config.ComponentProvider
import dev.coilix.context.modules.SampleModule
import dev.coilix.context.modules.SampleService
import java.net.URL
import java.util.Enumeration
import munit.FunSuite

final class ServiceLoaderModuleLoaderTest extends FunSuite {

  test("loads the modules listed in META-INF/services") {
    given ComponentProvider = ComponentProvider.builtIn
    val modules             = ModuleLoader.default.load()
    assertEquals(modules.map(_.getClass), List(classOf[SampleModule]))
    assertEquals(modules.flatMap(_.components), List(classOf[SampleService]))
  }

  test("skips a module disabled in the configuration") {
    given ComponentProvider = Providers.fromHocon("coilix.modules.sample.enabled = false")
    assertEquals(ModuleLoader.default.load(), Nil)
  }

  test("keeps a module enabled explicitly in the configuration") {
    given ComponentProvider = Providers.fromHocon("coilix.modules.sample.enabled = true")
    assertEquals(ModuleLoader.default.load().map(_.name), List("sample"))
  }

  test("finds no modules through a class loader that does not list any") {
    val loader = ServiceLoaderModuleLoader(ClassLoader.getPlatformClassLoader, ComponentProvider.builtIn.environment)
    assertEquals(loader.load(), Nil)
  }

  test("leaves out the disabled modules and sorts the others by name") {
    val environment = Providers.fromHocon("coilix.modules.sample.enabled = false").environment
    assertEquals(ServiceLoaderModuleLoader(unordered, environment).load().map(_.name), List("audit", "billing"))
  }

  private def unordered: ClassLoader =
    new ClassLoader(getClass.getClassLoader) {
      override def getResources(name: String): Enumeration[URL] = getParent.getResources(s"unordered/$name")
    }
}
