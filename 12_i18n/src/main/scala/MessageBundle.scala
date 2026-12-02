package dev.coilix.i18n

import dev.coilix.common.i18n.PluralCategory

/**
 * The translated texts of one language, by key, as read from its message files.
 *
 * A key may have plural forms as separate entries with the form in brackets, such as `jobs.open[one]` and
 * `jobs.open[few]`, next to or instead of the plain `jobs.open`.
 *
 * @param texts
 *   the texts by key, plural forms included
 */
case class MessageBundle(texts: Map[String, String] = Map.empty) {

  /**
   * The text for `key`: its form for `category` when there is one, then its `other` form, then the plain entry.
   *
   * @param category
   *   the plural form the number of the message needs, or `None` for a message without a number
   */
  def text(key: String, category: Option[PluralCategory]): Option[String] = {
    val forms = category.toList.flatMap(form => List(form, PluralCategory.Other)).distinct.map(form => s"$key[${form.tag}]")
    (forms :+ key).collectFirst(Function.unlift(texts.get))
  }

  /** The texts of both bundles, with those of `other` replacing the ones of the same key. */
  def ++(other: MessageBundle): MessageBundle = MessageBundle(texts ++ other.texts)

  /** The texts of `key`: its plain entry and each of its plural forms. */
  def forms(key: String): List[String] =
    texts.collect { case (entry, text) if entry == key || entry.startsWith(s"$key[") => text }.toList

  /** The keys of the texts, plural forms reduced to their key. */
  def keys: Set[String] = texts.keySet.map(key => key.takeWhile(_ != '['))
}
