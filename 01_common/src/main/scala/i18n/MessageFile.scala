package dev.coilix.common
package i18n

import java.io.StringReader
import java.util.Locale
import java.util.Properties
import scala.jdk.CollectionConverters.*

/**
 * The content of one generated message file of a language: the texts by key, with plural forms as separate keys such as
 * `jobs.open[few]`, and the English text written above each message as a comment.
 *
 * @param texts
 *   the texts by key
 * @param english
 *   the English text above each message, by the key of the message
 */
case class MessageFile(texts: Map[String, String], english: Map[String, String]) {

  /** The keys of the messages, plural forms reduced to their key. */
  def messageKeys: Set[String] = texts.keySet.map(MessageFile.messageKey)
}

/** Reading and writing message files in the format of `java.util.Properties`, in UTF-8. */
object MessageFile {

  private val entry = """^\s*([^#!\s=:][^\s=:]*)\s*[=:].*$""".r

  private val header =
    List(
      "# Generated from the message catalogs by MessageFilesGenerator. Translate the texts after =, keep the keys and comments,",
      "# and run the generator again after the messages in the code change."
    ).mkString("", "\n", "\n")

  /** The file of `content`. */
  def parse(content: String): MessageFile = {
    val properties = Properties()
    properties.load(StringReader(content))
    MessageFile(properties.asScala.toMap, englishOf(content.linesIterator.toList))
  }

  /** The content of the file of `language` for `definitions`, keeping the texts of `existing` for the same keys. */
  def render(definitions: List[MessageDefinition], language: Locale, existing: MessageFile): String =
    definitions
      .sortBy(_.key)
      .map(definition => block(definition, PluralRule.of(language), existing))
      .mkString(s"$header\n", "\n", "")

  /** The keys `definition` needs in a file of a language with `rule`: one per plural form for a message with a count. */
  def keysOf(definition: MessageDefinition, rule: PluralRule): List[String] =
    if (definition.placeholders.contains("count")) rule.categories.map(category => s"${definition.key}[${category.tag}]")
    else List(definition.key)

  /** The key of the message of `key`, without its plural form. */
  def messageKey(key: String): String = key.takeWhile(_ != '[')

  private def block(definition: MessageDefinition, rule: PluralRule, existing: MessageFile): String =
    (s"# ${definition.template}" :: keysOf(definition, rule).map(key => s"$key = ${escaped(existing.texts.getOrElse(key, ""))}"))
      .mkString("", "\n", "\n")

  private def englishOf(lines: List[String]): Map[String, String] =
    lines
      .zip(lines.drop(1))
      .collect { case (comment, entry(key)) if comment.startsWith("# ") => messageKey(key) -> comment.drop(2) }
      .toMap

  private def escaped(text: String): String =
    text.flatMap {
      case '\\'  => "\\\\"
      case '\n'  => "\\n"
      case other => other.toString
    }.replaceFirst("^ ", "\\\\ ")
}
