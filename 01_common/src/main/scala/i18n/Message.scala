package dev.coilix.common
package i18n

/**
 * A text for people, kept as a key with named arguments so that it can be shown in their language.
 *
 * The `default` text is complete and in English: logs, exceptions and applications without translations use it as it is. A
 * translation looks the key up in the message files of the application and fills its `{name}` placeholders with the
 * `arguments`; an argument named `count` also chooses the plural form.
 *
 * ```scala
 * val reminder = Message("service.reminder", s"$count jobs wait for $plate", Map("count" -> count.toString, "plate" -> plate))
 * ```
 *
 * @param key
 *   the stable name of the text, such as `service.reminder`, which clients and translators can rely on
 * @param default
 *   the complete text in English
 * @param arguments
 *   the values of the placeholders, by name
 */
case class Message(key: String, default: String, arguments: Map[String, String] = Map.empty) {

  /** This message with one more argument, replacing an argument of the same name. */
  def withArgument(name: String, value: String): Message =
    copy(arguments = arguments.updated(name, value))

  /** The default text. */
  override def toString: String = default
}
