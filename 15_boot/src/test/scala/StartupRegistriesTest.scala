package dev.coilix.boot

import cats.effect.IO
import com.typesafe.config.ConfigFactory
import dev.coilix.boot.registries.Badges
import dev.coilix.boot.registries.GoldBadge
import dev.coilix.boot.registries.ShinyGoldBadge
import dev.coilix.common.registry.Registries
import dev.coilix.common.registry.RegistryContext
import dev.coilix.common.registry.RegistryError
import dev.coilix.common.registry.RegistryException
import dev.coilix.config.ComponentProvider
import dev.coilix.config.Environment
import dev.coilix.config.TypesafeConfigTree
import dev.coilix.context.CoilixModules
import dev.coilix.context.ConfigurableApplicationContext
import munit.CatsEffectSuite

final class StartupRegistriesTest extends CatsEffectSuite {

  test("a registry initialized outside an application has no filter beans") {
    Badges.init(RegistryContext.empty).map(_ => assertEquals(Badges.keys, List("gold", "silver")))
  }

  test("the startup initializes the registries with the configuration and the filter beans of the context") {
    started("", "dev.coilix.boot.registries.filter").map(result =>
      assertEquals(result.map(_ => (Badges.keys, Badges.get("gold"))), Right((List("gold"), Some(GoldBadge))))
    )
  }

  test("the startup makes every registry a bean") {
    startedWith("", "dev.coilix.boot.empty")(context =>
      (context.getBeanByName("registries"), context.getBeanByName("coilixModules"), context.getBeanByName("badges"))
    ).map(beans => assertEquals(beans, Right((Some(Registries), Some(CoilixModules), Some(Badges)))))
  }

  test("a registry with errors stops the startup and lists them") {
    started("badges.shiny = true", "dev.coilix.boot.empty").map(result =>
      assertEquals(
        result.left.map(_.text.default),
        Left(
          StartupError
            .InvalidRegistries(List(RegistryError.DuplicateKey("badges", "gold", List(GoldBadge, ShinyGoldBadge).map(nameOf))))
            .text
            .default
        )
      )
    )
  }

  test("the error of invalid registries throws a registry exception") {
    val errors = List(RegistryError.MissingKey("badges", "bronze"))
    assertEquals(
      StartupError.InvalidRegistries(errors).exception match {
        case exception: RegistryException => exception.errors
        case _ => Nil
      },
      errors
    )
  }

  private def started(hocon: String, basePackage: String): IO[Either[StartupError, Unit]] =
    startedWith(hocon, basePackage)(_ => ())

  private def startedWith[A](hocon: String, basePackage: String)(
    read: ConfigurableApplicationContext => A
  ): IO[Either[StartupError, A]] = {
    given ComponentProvider =
      ComponentProvider.from(Environment.of(TypesafeConfigTree(ConfigFactory.parseString(hocon))))
    CoilixBootstrap.default.start(List(basePackage), Nil, Nil).value.use(result => IO(result.map(read)))
  }

  private def nameOf(badge: AnyRef): String = badge.getClass.getName
}
