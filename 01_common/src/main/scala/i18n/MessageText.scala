package dev.coilix.common
package i18n

/**
 * A message without values, defined in a [[dev.coilix.common.i18n.MessageCatalog]]:
 *
 * ```scala
 * object ShopMessages extends MessageCatalog("shop") {
 *   val closed: MessageText = MessageText("The shop is closed")
 * }
 *
 * ShopMessages.closed.message  // key shop.closed
 * ```
 *
 * `MessageText(text)` takes the key from the name of the `val`, with the prefix of the catalog, and must be assigned directly
 * to a `val`.
 */
case class MessageText(key: String, template: String) extends MessageDefinition {

  override def placeholders: List[String] = Nil

  /** The message, with the English text as its default text. */
  def message: Message = Message(key, template)
}

/** Creates texts whose key comes from the name of the `val` that holds them. */
object MessageText {

  /** A text whose key is the name of the `val` it is assigned to, in words separated by dots, after the catalog prefix. */
  inline def apply(inline text: String): MessageText =
    ${ MessageMacros.text('text) }
}
