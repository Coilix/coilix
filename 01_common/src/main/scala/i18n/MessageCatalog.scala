package dev.coilix.common
package i18n

/**
 * An object that defines the messages of a library or an application as `val`s of [[dev.coilix.common.i18n.MessageText]],
 * [[dev.coilix.common.i18n.MessageTemplate]], [[dev.coilix.common.validation.Violation]] and
 * [[dev.coilix.common.validation.ViolationTemplate]]. Their keys start with `keyPrefix`:
 *
 * ```scala
 * @Registered
 * object ShopMessages extends MessageCatalog("shop") {
 *   val closed: MessageText = MessageText("The shop is closed")                          // shop.closed
 *   val tooMany: ViolationTemplate[Int] = ViolationTemplate[Int]("At most %s items")(_.toString)  // shop.too.many
 * }
 * ```
 *
 * A catalog is an object annotated with `@Registered`, which puts it into the registry
 * [[dev.coilix.common.i18n.MessageCatalogs]]. From there
 * [[dev.coilix.common.i18n.MessageFilesGenerator]] writes the message files of each language, with the English text above
 * each key and empty texts to translate, and [[dev.coilix.common.i18n.MessageFilesCheck]] fails a test when the files no
 * longer match the code.
 *
 * @param keyPrefix
 *   the start of the keys of the catalog, such as `coilix.config`, or empty for keys without a prefix
 */
abstract class MessageCatalog(val keyPrefix: String) {

  /** The messages of this catalog, read from its `val`s, by key. */
  def definitions: List[MessageDefinition] =
    getClass.getMethods.toList
      .filter(method => method.getParameterCount == 0 && classOf[MessageDefinition].isAssignableFrom(method.getReturnType))
      .flatMap(method => definitionOf(method.invoke(this)))
      .distinctBy(_.key)
      .sortBy(_.key)

  private def definitionOf(value: Any): Option[MessageDefinition] =
    value match {
      case definition: MessageDefinition => Some(definition)
      case _ => None
    }
}

/** Keys of the messages of catalogs. */
object MessageCatalog {

  /** The key of the message `name` in a catalog with `prefix`. */
  def keyOf(prefix: String, name: String): String = if (prefix.isEmpty) name else s"$prefix.$name"
}
