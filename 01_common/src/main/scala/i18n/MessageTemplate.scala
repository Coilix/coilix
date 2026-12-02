package dev.coilix.common
package i18n

/**
 * A message whose values are read from an input of type `T`, defined in a [[dev.coilix.common.i18n.MessageCatalog]]:
 *
 * ```scala
 * object ShopMessages extends MessageCatalog("shop") {
 *   val outOfStock: MessageTemplate[Product] = MessageTemplate[Product]("%s has only %s pieces left")(_.name, _.stock.toString)
 * }
 *
 * ShopMessages.outOfStock.template                // {name} has only {stock} pieces left
 * ShopMessages.outOfStock(Product("Tyre", 2))     // key shop.out.of.stock, arguments name and stock
 * ```
 *
 * Each `%s` takes the value of the function at its position. The placeholder in the message files is named after the field
 * the function reads (`_.name` gives `{name}`, `_.stock.toString` gives `{stock}`), or after its position (`{0}`) when it
 * reads no field, such as `_.toString` or `_._1`. Writing `MessageTemplate(template)(arguments)` checks at compile time that
 * the template has only `%s` placeholders, one per function, and that the names do not repeat.
 *
 * @param format
 *   the English text with a `%s` for each value
 */
case class MessageTemplate[T](key: String, format: String, arguments: List[MessageArgument[T]]) extends MessageDefinition {

  require(!format.matches("(?s).*%(?!s).*"), s"Message template '$format' may contain only %s placeholders")

  require(
    MessageMacros.formatPlaceholders(format) == arguments.size,
    s"Message template '$format' has ${MessageMacros.formatPlaceholders(format)} placeholders, but ${arguments.size} arguments"
  )

  override def placeholders: List[String] = arguments.map(_.name)

  override def template: String = MessageTemplate.named(format, placeholders)

  /** The message for `input`: its values by name and the English text with them. */
  def apply(input: T): Message = {
    val values = arguments.map(argument => argument.name -> argument.value(input))
    Message(key, format.format(values.map(_._2)*), values.toMap)
  }
}

/** Creates templates whose key comes from the name of the `val` that holds them. */
object MessageTemplate {

  /** A template whose key is the name of the `val` it is assigned to, in words separated by dots, after the catalog prefix. */
  inline def apply[T](inline format: String)(inline arguments: (T => String)*): MessageTemplate[T] =
    ${ MessageMacros.template[T]('format, 'arguments) }

  /** `format` with each `%s` replaced by the placeholder of the name at its position. */
  def named(format: String, names: List[String]): String =
    names.foldLeft(format)((text, name) => text.replaceFirst("%s", java.util.regex.Matcher.quoteReplacement(s"{$name}")))
}
