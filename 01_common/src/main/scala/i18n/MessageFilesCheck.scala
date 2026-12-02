package dev.coilix.common
package i18n

import cats.effect.IO
import cats.syntax.all.*
import java.net.URL
import java.nio.charset.StandardCharsets
import java.util.Locale
import scala.jdk.CollectionConverters.*

/**
 * Compares the message files of a module with the messages its code defines, so a test fails when a message was added,
 * removed or changed in the code and [[dev.coilix.common.i18n.MessageFilesGenerator]] was not run, or when a text is not
 * translated yet:
 *
 * ```scala
 * test("the message files match the code") {
 *   MessageFilesCheck.problems(ShopMessages, "messages", List(Locale.forLanguageTag("pl"))).assertEquals(Nil)
 * }
 * ```
 *
 * The module is the classpath entry (a directory or a jar) of the catalog passed in: the check reads its listing of catalogs
 * and its files of `baseName`, not those of other modules.
 */
object MessageFilesCheck {

  /** The problems of the files of `baseName` in `locales` in the module of `catalog`, one line each, or nothing. */
  def problems(catalog: MessageCatalog, baseName: String, locales: List[Locale]): IO[List[String]] = {
    val classLoader = catalog.getClass.getClassLoader
    val module      = catalog.getClass.getProtectionDomain.getCodeSource.getLocation.toString
    for {
      listing  <- resource(classLoader, module, MessageCatalog.listing).map(_.getOrElse(""))
      catalogs <- MessageCatalogs.load(listing, classLoader)
      files    <- locales.traverse(locale => resource(classLoader, module, fileName(baseName, locale)).tupleLeft(locale))
    } yield {
      val definitions = catalogs.flatMap(_.definitions)
      unlisted(catalog, listing) ++ repeated(definitions) ++ files.flatMap((locale, content) =>
        problemsOfFile(definitions, fileName(baseName, locale), locale, content)
      )
    }
  }

  /** The problems of `file` of the language `locale` against `definitions`, one line each, or nothing. */
  def compare(definitions: List[MessageDefinition], file: MessageFile, locale: Locale): List[String] = {
    val rule  = PluralRule.of(locale)
    val known = definitions.map(_.key).toSet
    definitions.flatMap(definition => problemsOf(definition, file, rule)) ++
      (file.messageKeys -- known).toList.sorted.map(key => s"$key is not in the code, run MessageFilesGenerator")
  }

  /** The name of the file of `baseName` for `locale`, such as `messages_pl.properties`. */
  def fileName(baseName: String, locale: Locale): String = s"${baseName}_$locale.properties"

  private def problemsOfFile(
    definitions: List[MessageDefinition],
    name:        String,
    locale:      Locale,
    content:     Option[String]
  ): List[String] =
    content.fold(List(s"$name: no file, run MessageFilesGenerator"))(text =>
      compare(definitions, MessageFile.parse(text), locale).map(problem => s"$name: $problem")
    )

  private def problemsOf(definition: MessageDefinition, file: MessageFile, rule: PluralRule): List[String] = {
    val keys    = MessageFile.keysOf(definition, rule)
    val missing = keys.filterNot(file.texts.contains)
    if (missing.nonEmpty) missing.map(key => s"$key is missing, run MessageFilesGenerator")
    else changed(definition, file) ++ keys.flatMap(key => textProblems(definition, key, file.texts.getOrElse(key, "")))
  }

  private def changed(definition: MessageDefinition, file: MessageFile): List[String] =
    Option
      .when(!file.english.get(definition.key).contains(definition.template))(
        s"${definition.key} has another English text in the code, run MessageFilesGenerator and check the translation"
      )
      .toList

  private def textProblems(definition: MessageDefinition, key: String, text: String): List[String] =
    if (text.trim.isEmpty) List(s"$key is not translated")
    else
      (Placeholders.names(text) -- definition.placeholders).toList.sorted.map(name => s"$key has the unknown placeholder {$name}")

  private def unlisted(catalog: MessageCatalog, listing: String): List[String] = {
    val name = catalog.getClass.getName.stripSuffix("$")
    Option.when(!MessageCatalogs.names(listing).contains(name))(s"$name is not listed in ${MessageCatalog.listing}").toList
  }

  private def repeated(definitions: List[MessageDefinition]): List[String] =
    definitions.groupBy(_.key).collect { case (key, same) if same.size > 1 => s"$key is defined ${same.size} times" }.toList.sorted

  private def resource(classLoader: ClassLoader, module: String, name: String): IO[Option[String]] =
    IO.blocking(classLoader.getResources(name).asScala.find(_.toString.contains(module))).flatMap(_.traverse(read))

  private def read(url: URL): IO[String] =
    IO.blocking(scala.util.Using.resource(url.openStream())(stream => String(stream.readAllBytes(), StandardCharsets.UTF_8)))
}
