package dev.coilix.common
package i18n

import cats.effect.IO
import cats.effect.Resource
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.util.Comparator
import java.util.Locale
import munit.CatsEffectSuite

class MessageFilesTest extends CatsEffectSuite {

  private val polish = Locale.forLanguageTag("pl")

  private val directory = ResourceFunFixture(
    Resource.make(IO.blocking(Files.createTempDirectory("messages")))(path =>
      IO.blocking(Files.walk(path).sorted(Comparator.reverseOrder()).forEach(Files.delete(_)))
    )
  )

  private val translated =
    """# The shop is closed
      |shop.closed = Sklep jest zamknięty
      |
      |# The name is missing
      |shop.no.name = Brak imienia
      |
      |# {count} open jobs
      |shop.open.jobs[one] = {count} otwarte zlecenie
      |shop.open.jobs[few] = {count} otwarte zlecenia
      |shop.open.jobs[many] = {count} otwartych zleceń
      |""".stripMargin

  private val jobs = MessageTemplate[Int]("shop.open.jobs", "%s open jobs", List(MessageArgument("count", _.toString)))

  private val definitions = List(ShopMessages.closed, ShopMessages.noName, jobs)

  test("finds no problems in a file that translates every message of the code") {
    assertEquals(MessageFilesCheck.compare(definitions, MessageFile.parse(translated), polish), Nil)
  }

  test("reports missing, untranslated, changed, unknown and removed messages") {
    val file = MessageFile.parse(
      """# The shop was closed
        |shop.closed = Sklep jest zamknięty {hours}
        |
        |# The name is missing
        |shop.no.name =
        |
        |# Removed
        |shop.removed = Usunięty
        |""".stripMargin
    )
    assertEquals(
      MessageFilesCheck.compare(definitions, file, polish),
      List(
        "shop.closed has another English text in the code, run MessageFilesGenerator and check the translation",
        "shop.closed has the unknown placeholder {hours}",
        "shop.no.name is not translated",
        "shop.open.jobs[one] is missing, run MessageFilesGenerator",
        "shop.open.jobs[few] is missing, run MessageFilesGenerator",
        "shop.open.jobs[many] is missing, run MessageFilesGenerator",
        "shop.removed is not in the code, run MessageFilesGenerator"
      )
    )
  }

  test("writes every key with its English text and plural forms, keeping the translated texts") {
    val existing = MessageFile.parse("shop.closed = Zamknięte\nshop.removed = Usunięty\n")
    val content  = MessageFile.render(definitions, polish, existing)
    assert(content.contains("# The shop is closed\nshop.closed = Zamknięte\n"), content)
    assert(
      content.contains("# {count} open jobs\nshop.open.jobs[one] = \nshop.open.jobs[few] = \nshop.open.jobs[many] = \n"),
      content
    )
    assert(!content.contains("shop.removed"), content)
    assertEquals(MessageFile.parse(content).english("shop.open.jobs"), "{count} open jobs")
  }

  test("escapes backslashes, new lines and a leading space of a text") {
    val text    = MessageText("shop.path", "Path")
    val content = MessageFile.render(List(text), polish, MessageFile(Map("shop.path" -> " C:\\shop\nnext"), Map.empty))
    assertEquals(MessageFile.parse(content).texts("shop.path"), " C:\\shop\nnext")
  }

  test("checks the files of the module of a catalog on the classpath") {
    MessageFilesCheck
      .problems(ShopMessages, "shop/messages", List(polish, Locale.GERMAN))
      .assertEquals(
        List(
          "shop/messages_pl.properties: shop.too.young is not translated",
          "shop/messages_de.properties: no file, run MessageFilesGenerator"
        )
      )
  }

  directory.test("generates the files of the catalogs listed in a resources directory") { root =>
    val listing = root.resolve(MessageCatalog.listing)
    for {
      _       <- IO.blocking(Files.createDirectories(listing.getParent))
      _       <- IO.blocking(Files.writeString(listing, "# Catalogs\ndev.coilix.common.i18n.ShopMessages\n", StandardCharsets.UTF_8))
      paths   <- MessageFilesGenerator.generate(root, "shop/messages", List(polish), getClass.getClassLoader)
      content <- IO.blocking(Files.readString(paths.head, StandardCharsets.UTF_8))
    } yield {
      assertEquals(paths, List(root.resolve(Path.of("shop", "messages_pl.properties"))))
      assertEquals(MessageFile.parse(content).messageKeys, ShopMessages.definitions.map(_.key).toSet)
    }
  }

  test("refuses a listed name that is not a catalog") {
    MessageCatalogs.load("java.lang.String", getClass.getClassLoader).attempt.map(result => assert(result.isLeft, result))
  }
}
