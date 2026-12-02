package dev.coilix.i18n

import cats.effect.IO
import cats.effect.Resource
import com.typesafe.config.ConfigFactory
import dev.coilix.common.i18n.Message
import dev.coilix.concurrency.ConcurrencyModule
import dev.coilix.config.ComponentProvider
import dev.coilix.config.Environment
import dev.coilix.config.TypesafeConfigTree
import dev.coilix.context.ApplicationContextBuilder
import dev.coilix.context.BeanDefinitionFactory
import dev.coilix.context.ConfigurableApplicationContext
import dev.coilix.context.ContextError
import dev.coilix.context.RegisteredBean
import dev.coilix.context.ServiceLoaderModuleLoader
import java.util.Locale
import munit.CatsEffectSuite

final class I18nModuleTest extends CatsEffectSuite {
  private given ComponentProvider = ComponentProvider.builtIn

  private def context(config: String, singletons: List[RegisteredBean] = Nil): Resource[IO, ConfigurableApplicationContext] = {
    val environment = Environment.of(TypesafeConfigTree(ConfigFactory.parseString(config)))
    ContextError.raised(
      ApplicationContextBuilder.default.create(
        (ConcurrencyModule().components ++ I18nModule().components).flatMap(BeanDefinitionFactory.default.create),
        RegisteredBean.of[Environment]("environment", environment) :: singletons,
        ConcurrencyModule().effectInterpreter
      )
    )
  }

  test("is found on the classpath") {
    assert(ServiceLoaderModuleLoader(getClass.getClassLoader, Environment.empty).load().exists(_.name == "i18n"))
  }

  test("reads the languages and message files from coilix.i18n") {
    context("""coilix.i18n { default-locale = pl_PL, locales = [en], bundles = ["i18n/shop"] }""").use { context =>
      IO {
        val translator = context.getBean[Translator]
        assertEquals(translator.locales, List(Locale.forLanguageTag("pl-PL"), Locale.ENGLISH))
        assertEquals(translator.translate(Message("greeting", "Hi", Map("name" -> "Ola"))), "Cześć Ola")
        assertEquals(context.getBean[I18nSettings].baseNames, List("coilix/messages", "i18n/shop"))
      }
    }
  }

  test("without settings supports English with the files messages*.properties") {
    context("").use(context => IO(assertEquals(context.getBean[I18nSettings], I18nSettings())))
  }

  test("a translator of the application replaces the one of the module") {
    context("", List(RegisteredBean.of[Translator]("ownTranslator", Translator.untranslated))).use { context =>
      IO(assertEquals(context.getBean[Translator], Translator.untranslated))
    }
  }
}
