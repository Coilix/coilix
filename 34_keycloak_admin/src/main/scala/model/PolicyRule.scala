package dev.coilix.keycloak.admin
package model

import dev.coilix.json.JsonObject
import io.circe.Decoder
import io.circe.DecodingFailure
import io.circe.HCursor
import io.circe.Json
import io.circe.JsonObject as Fields

/**
 * What a policy checks, or what a permission covers, with the fields of its type. Keycloak writes the rule next to the common
 * fields of the policy and tells it by `type`; [[dev.coilix.keycloak.admin.model.PolicyRule.Custom]] keeps the fields of a type the client has no case for, such as one of
 * a provider of the server.
 */
sealed trait PolicyRule {

  /** The type Keycloak names the rule by, such as `role`. */
  def kind: String
}

/** The rules by type. */
object PolicyRule {

  /**
   * Grants users with the roles (`role`).
   *
   * @param roles
   *   the roles by id; a new policy may name a realm role by its name
   * @param fetchRoles
   *   whether Keycloak reads the roles of the user instead of those in the token
   */
  case class Role(roles: List[PolicyRole], fetchRoles: Option[Boolean] = None) extends PolicyRule derives JsonObject {
    override def kind: String = "role"
  }

  /** Grants the users by id (`user`). */
  case class User(users: List[String]) extends PolicyRule derives JsonObject {
    override def kind: String = "user"
  }

  /** Grants requests of the clients by id; a new policy may name them by `clientId` (`client`). */
  case class Client(clients: List[String]) extends PolicyRule derives JsonObject {
    override def kind: String = "client"
  }

  /**
   * Grants members of the groups (`group`).
   *
   * @param groupsClaim
   *   the claim of the token holding the groups, when Keycloak should read them from it
   */
  case class Group(groups: List[PolicyGroup], groupsClaim: Option[String] = None) extends PolicyRule derives JsonObject {
    override def kind: String = "group"
  }

  /** Grants requests with the client scopes by id; a new policy may name them (`client-scope`). */
  case class ClientScope(clientScopes: List[PolicyClientScope]) extends PolicyRule derives JsonObject {
    override def kind: String = "client-scope"
  }

  /**
   * Grants requests within a time (`time`). Each bound is optional; the pairs such as `hour` and `hourEnd` form ranges.
   *
   * @param notBefore
   *   the first moment, as `yyyy-MM-dd HH:mm:ss`
   * @param notOnOrAfter
   *   the moment it stops, as `yyyy-MM-dd HH:mm:ss`
   */
  case class Time(
    notBefore:    Option[String] = None,
    notOnOrAfter: Option[String] = None,
    dayMonth:     Option[String] = None,
    dayMonthEnd:  Option[String] = None,
    month:        Option[String] = None,
    monthEnd:     Option[String] = None,
    year:         Option[String] = None,
    yearEnd:      Option[String] = None,
    hour:         Option[String] = None,
    hourEnd:      Option[String] = None,
    minute:       Option[String] = None,
    minuteEnd:    Option[String] = None
  ) extends PolicyRule derives JsonObject {
    override def kind: String = "time"
  }

  /**
   * Grants when a claim of the token matches a pattern (`regex`).
   *
   * @param targetContextAttributes
   *   whether the claim is an attribute of the evaluation context instead of the token
   */
  case class Regex(targetClaim: String, pattern: String, targetContextAttributes: Boolean = false) extends PolicyRule
      derives JsonObject {
    override def kind: String = "regex"
  }

  /** Decides by the policies, by id or by name when new, and the decision strategy of the policy (`aggregate`). */
  case class Aggregate(policies: List[String] = Nil) extends PolicyRule derives JsonObject {
    override def kind: String = "aggregate"
  }

  /**
   * Gives the resources, by id or name, or all resources of `resourceType`, to whom the policies grant (`resource`).
   *
   * @param policies
   *   the policies by id, or by name when new
   */
  case class ResourcePermission(
    resources:    List[String]   = Nil,
    resourceType: Option[String] = None,
    policies:     List[String]   = Nil
  ) extends PolicyRule derives JsonObject {
    override def kind: String = "resource"
  }

  /**
   * Gives the scopes of the resources, or of all resources of `resourceType`, to whom the policies grant (`scope`). Ids, or names
   * when new.
   */
  case class ScopePermission(
    resources:    List[String]   = Nil,
    scopes:       List[String]   = Nil,
    resourceType: Option[String] = None,
    policies:     List[String]   = Nil
  ) extends PolicyRule derives JsonObject {
    override def kind: String = "scope"
  }

  /** A rule of type `kind` with its fields as Keycloak writes them. */
  case class Custom(kind: String, fields: Fields = Fields.empty) extends PolicyRule

  /** Writes a rule as its fields with `type`, and reads one by its `type`. */
  given JsonObject[PolicyRule] =
    JsonObject.instance(
      (rule: PolicyRule) => Json.fromJsonObject(fields(rule).add("type", Json.fromString(rule.kind))),
      Decoder.instance(decoded)
    )

  /** The fields of `rule`, without `type`. */
  def fields(rule: PolicyRule): Fields =
    rule match {
      case role:      Role               => written(role)
      case user:      User               => written(user)
      case client:    Client             => written(client)
      case group:     Group              => written(group)
      case scope:     ClientScope        => written(scope)
      case time:      Time               => written(time)
      case regex:     Regex              => written(regex)
      case aggregate: Aggregate          => written(aggregate)
      case resource:  ResourcePermission => written(resource)
      case scope:     ScopePermission    => written(scope)
      case custom:    Custom             => custom.fields
    }

  /** The rule of type `kind` read from `fields`, a [[dev.coilix.keycloak.admin.model.PolicyRule.Custom]] one for a type without a case. */
  def read(kind: String, fields: Fields): Either[String, PolicyRule] = {
    val json = Json.fromJsonObject(fields)
    val rule = kind match {
      case "role"         => json.as[Role]
      case "user"         => json.as[User]
      case "client"       => json.as[Client]
      case "group"        => json.as[Group]
      case "client-scope" => json.as[ClientScope]
      case "time"         => json.as[Time]
      case "regex"        => json.as[Regex]
      case "aggregate"    => json.as[Aggregate]
      case "resource"     => json.as[ResourcePermission]
      case "scope"        => json.as[ScopePermission]
      case other          => Right(Custom(other, fields))
    }
    rule.left.map(failure => s"${failure.message} at ${failure.pathToRootString.getOrElse("the root")}")
  }

  private def decoded(cursor: HCursor): Decoder.Result[PolicyRule] =
    for {
      kind  <- cursor.get[String]("type")
      found <- cursor.focus.flatMap(_.asObject).toRight(DecodingFailure("Expected an object", cursor.history))
      rule  <- read(kind, found.remove("type")).left.map(DecodingFailure(_, cursor.history))
    } yield rule

  private def written[A](rule: A)(using encoder: JsonObject[A]): Fields =
    encoder(rule).asObject.getOrElse(Fields.empty).filter((_, value) => !value.isNull)
}
