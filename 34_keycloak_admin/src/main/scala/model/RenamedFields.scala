package dev.coilix.keycloak.admin
package model

import dev.coilix.json.JsonObject
import io.circe.JsonObject as Fields

/** Gives a derived JSON form the field names Keycloak uses where they are not valid or usual Scala names, such as `_id`. */
private[admin] object RenamedFields {

  /** `derived` with each field `scala -> keycloak` written and read under its Keycloak name. */
  def apply[A](derived: JsonObject[A], names: (String, String)*): JsonObject[A] =
    JsonObject.instance(
      derived.mapJson(_.mapObject(rename(_, names))),
      derived.prepare(_.withFocus(_.mapObject(rename(_, names.map(_.swap)))))
    )

  private def rename(fields: Fields, names: Seq[(String, String)]): Fields =
    names.foldLeft(fields) { case (renamed, (from, to)) => renamed(from).fold(renamed)(renamed.remove(from).add(to, _)) }
}
