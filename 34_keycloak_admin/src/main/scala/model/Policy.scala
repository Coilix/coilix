package dev.coilix.keycloak.admin
package model

import dev.coilix.json.JsonObject
import io.circe.Json
import io.circe.JsonObject as Fields

/**
 * A policy or a permission of a resource server with its whole rule, as Keycloak writes it by its type. A new one has no id:
 *
 * ```scala
 * Policy("clerks", PolicyRule.Role(List(PolicyRole("clerk", required = true))))
 * Policy("view invoices", PolicyRule.ScopePermission(resources = List("invoice"), scopes = List("view"), policies = List("clerks")))
 * ```
 *
 * @param logic
 *   whether the policy grants when its rule holds or when it does not
 * @param decisionStrategy
 *   how the policies of an aggregate policy or a permission make one decision
 */
case class Policy(
  name:             String,
  rule:             PolicyRule,
  id:               Option[String]   = None,
  description:      Option[String]   = None,
  logic:            PolicyLogic      = PolicyLogic.Positive,
  decisionStrategy: DecisionStrategy = DecisionStrategy.Unanimous
)

/** Reads and writes [[dev.coilix.keycloak.admin.model.Policy]] with its rule beside the common fields. */
object Policy {

  private val common = Set("id", "name", "description", "logic", "decisionStrategy")

  private val derived = JsonObject.derived[Policy]

  /** The common fields with `type` and the fields of the rule in one object. */
  given JsonObject[Policy] =
    JsonObject.instance(derived.mapJson(_.mapObject(flattened)), derived.prepare(_.withFocus(_.mapObject(nested))))

  private def flattened(fields: Fields): Fields = {
    val rule = fields("rule").flatMap(_.asObject).getOrElse(Fields.empty)
    Fields.fromIterable(fields.remove("rule").toList ++ rule.toList)
  }

  private def nested(fields: Fields): Fields = {
    val (own, rule) = fields.toList.partition((name, _) => common.contains(name))
    Fields.fromIterable(own :+ ("rule" -> Json.fromFields(rule)))
  }
}
