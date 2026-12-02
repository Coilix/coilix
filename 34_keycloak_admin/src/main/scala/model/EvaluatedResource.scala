package dev.coilix.keycloak.admin
package model

import dev.coilix.json.EncoderObject
import io.circe.Json

/**
 * A resource of a [[dev.coilix.keycloak.admin.model.PolicyEvaluation]], with the scopes to evaluate.
 *
 * @param id
 *   the id of the resource
 * @param scopes
 *   the names of the scopes; all scopes of the resource when empty
 */
case class EvaluatedResource(id: String, scopes: List[String] = Nil)

/** Writes [[dev.coilix.keycloak.admin.model.EvaluatedResource]] as the resource Keycloak expects. */
object EvaluatedResource {

  /** The id as `_id` and each scope as an object with its name. */
  given EncoderObject[EvaluatedResource] = EncoderObject.instance((resource: EvaluatedResource) =>
    Json.obj(
      "_id"    -> Json.fromString(resource.id),
      "scopes" -> Json.arr(resource.scopes.map(name => Json.obj("name" -> Json.fromString(name)))*)
    )
  )
}
