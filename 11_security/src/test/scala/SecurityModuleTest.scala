package dev.coilix.security

import cats.effect.IO
import com.typesafe.config.ConfigFactory
import dev.coilix.config.ComponentProvider
import dev.coilix.config.Environment
import dev.coilix.config.TypesafeConfigTree
import dev.coilix.context.ApplicationContextBuilder
import dev.coilix.context.BeanDefinitionFactory
import dev.coilix.context.ConfigurableApplicationContext
import dev.coilix.context.ContextError
import dev.coilix.context.RegisteredBean
import dev.coilix.security.shop.Orders
import dev.coilix.security.shop.ShopRole
import munit.CatsEffectSuite

final class SecurityModuleTest extends CatsEffectSuite {
  private given ComponentProvider = ComponentProvider.builtIn

  private val catalog = RegisteredBean.of[RoleCatalog]("shopRoles", RoleCatalog(ShopRole.values.toList))

  private def context(config: String, singletons: RegisteredBean*): IO[ConfigurableApplicationContext] = {
    val environment = Environment.of(TypesafeConfigTree(ConfigFactory.parseString(config)))
    ContextError
      .raised(
        ApplicationContextBuilder.default.create(
          SecurityModule().components.flatMap(BeanDefinitionFactory.default.create),
          RegisteredBean.of[Environment]("environment", environment) :: singletons.toList,
          None
        )
      )
      .use(IO.pure)
  }

  test("registers the default policy, resolver and authenticator with the roles of the catalogs") {
    context("coilix.security.client-id = shop-app", catalog).flatMap { built =>
      val auditor = Principal("u-3", "eve", clientRoles = Map("shop-app" -> Set("auditor")))
      built
        .getBean[AccessPolicy]
        .decide(AccessRule(permissions = Set(Orders.Read)), Some(auditor), AccessContext())
        .map { decision =>
          assertEquals(decision, AccessDecision.Granted)
          assert(built.getBean[Authenticator].isInstanceOf[NoAuthenticator])
          assertEquals(built.getBean[SecuritySettings].clientId, Some("shop-app"))
        }
    }
  }

  test("uses the permission resolver of the application instead of the default one") {
    val everything = new PermissionResolver {
      override def permissions(principal: Principal, context: AccessContext): IO[Set[Permission]] =
        IO.pure(Set(Orders.Refund))
    }
    context("", catalog, RegisteredBean.of[PermissionResolver]("everything", everything)).flatMap { built =>
      built
        .getBean[AccessPolicy]
        .decide(AccessRule(permissions = Set(Orders.Refund)), Some(Principal("u-4", "max")), AccessContext())
        .assertEquals(AccessDecision.Granted)
    }
  }

  test("stops the startup when two roles share a name") {
    val twin = new Role {
      override def name: String = "manager"
    }
    context("", catalog, RegisteredBean.of[RoleCatalog]("twins", RoleCatalog(List(twin)))).attempt.map { result =>
      assert(result.left.exists(error => messagesOf(error).exists(_.contains("manager (Realm)"))), result.toString)
    }
  }

  private def messagesOf(error: Throwable): List[String] =
    List.unfold(Option(error))(_.map(current => (String.valueOf(current.getMessage), Option(current.getCause))))
}
