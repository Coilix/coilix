package dev.coilix.common
package i18n

import scala.util.matching.Regex

/**
 * Fills the placeholders of a translated text. A placeholder is a name in braces, such as `{plate}` or `{0}`; one without a
 * value stays as it is, so a missing argument shows in the text instead of failing.
 *
 * ```scala
 * Placeholders.render("{count} jobs wait for {plate}", Map("count" -> "3", "plate" -> "KR 1234"))  // 3 jobs wait for KR 1234
 * ```
 */
object Placeholders {

  private val placeholder: Regex = """\{([^{}]+)\}""".r

  /** `template` with each placeholder replaced by the argument of the same name. */
  def render(template: String, arguments: Map[String, String]): String =
    placeholder.replaceAllIn(
      template,
      found => Regex.quoteReplacement(arguments.getOrElse(found.group(1).trim, found.matched))
    )

  /** The names of the placeholders of `template`, such as `count` and `plate`. */
  def names(template: String): Set[String] =
    placeholder.findAllMatchIn(template).map(_.group(1).trim).toSet
}
