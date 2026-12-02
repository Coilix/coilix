package dev.coilix.i18n

import cats.effect.IO
import cats.effect.Resource
import cats.syntax.all.*
import java.io.InputStreamReader
import java.net.URL
import java.nio.charset.StandardCharsets
import java.util.Locale
import java.util.Properties
import scala.jdk.CollectionConverters.*

/**
 * Reads message files: `.properties` files in UTF-8 on the classpath, named after a base name and a language, such as
 * `messages_pl.properties` or `messages_pt_BR.properties`, and `messages.properties` for texts of any language.
 *
 * Every file of that name on the classpath is read, so each library can bring its own. The texts of a later base name
 * replace those of an earlier one, so an application can change any text of Coilix.
 */
object MessageFiles {

  /** The texts of each of `locales` and of [[java.util.Locale.ROOT]], from the files of `baseNames`, in this order. */
  def load(classLoader: ClassLoader, baseNames: List[String], locales: List[Locale]): IO[Map[Locale, MessageBundle]] =
    (Locale.ROOT :: locales).distinct.traverse(locale => bundle(classLoader, baseNames, locale).tupleLeft(locale)).map(_.toMap)

  /** The name of the file of `baseName` for `locale`, such as `messages_pl.properties`. */
  def fileName(baseName: String, locale: Locale): String =
    if (locale == Locale.ROOT) s"$baseName.properties" else s"${baseName}_$locale.properties"

  private def bundle(classLoader: ClassLoader, baseNames: List[String], locale: Locale): IO[MessageBundle] =
    baseNames.traverse(baseName => files(classLoader, fileName(baseName, locale))).map(joined)

  private def files(classLoader: ClassLoader, name: String): IO[MessageBundle] =
    IO.blocking(classLoader.getResources(name).asScala.toList).flatMap(_.traverse(read)).map(joined)

  private def read(url: URL): IO[MessageBundle] =
    Resource
      .fromAutoCloseable(IO.blocking(InputStreamReader(url.openStream(), StandardCharsets.UTF_8)))
      .use(reader => IO.blocking(textsOf(reader)))

  private def textsOf(reader: InputStreamReader): MessageBundle = {
    val properties = Properties()
    properties.load(reader)
    MessageBundle(properties.stringPropertyNames.asScala.map(key => key -> properties.getProperty(key)).toMap)
  }

  private def joined(bundles: List[MessageBundle]): MessageBundle =
    bundles.foldLeft(MessageBundle())(_ ++ _)
}
