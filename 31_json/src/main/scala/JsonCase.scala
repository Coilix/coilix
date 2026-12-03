package dev.coilix.json

import scala.quoted.Type

/**
 * A case of a [[dev.coilix.json.JsonPlan.Choice]].
 *
 * @param name
 *   the name that writes the case: the name of its class, its `@TypeName` or the text value of a typed discriminator
 * @param aliases
 *   other names that read the case
 * @param key
 *   the singleton type of the enum case that a typed discriminator gives this case
 * @param plan
 *   how the case itself is written
 */
private[json] case class JsonCase(name: String, aliases: List[String], key: Option[Type[?]], plan: JsonPlan) {

  /** The names that read the case. */
  def names: List[String] =
    name :: aliases
}
