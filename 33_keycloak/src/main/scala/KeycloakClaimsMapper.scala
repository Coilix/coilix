package dev.coilix.keycloak

import cats.syntax.all.*
import com.nimbusds.jwt.JWTClaimsSet
import dev.coilix.security.AuthenticationError
import dev.coilix.security.Principal
import scala.jdk.CollectionConverters.*

/**
 * The default [[dev.coilix.keycloak.ClaimsMapper]] for the claims of Keycloak access tokens: `sub` is the id,
 * `preferred_username` the name, `realm_access.roles` the realm roles, `resource_access.<client>.roles` the roles of each
 * client, `scope` the scopes and `locale` the language. The attributes hold `realm` (the name of the allowed realm) and,
 * when present, `email`, `email_verified`, `given_name`, `family_name`, `name`, `sid` and `azp`.
 */
case class KeycloakClaimsMapper() extends ClaimsMapper {

  override def principal(token: VerifiedToken): Either[AuthenticationError, Principal] = {
    val claims = token.claims
    text(claims, "sub")
      .toRight(AuthenticationError.InvalidCredentials(
        "the token has no subject; set introspection for its realm to accept lightweight access tokens"
      ))
      .map { subject =>
        Principal(
          id          = subject,
          name        = text(claims, "preferred_username").getOrElse(subject),
          realmRoles  = objectClaim(claims, "realm_access").map(rolesOf).getOrElse(Set.empty),
          clientRoles = objectClaim(claims, "resource_access").map(clientRolesOf).getOrElse(Map.empty),
          scopes      = text(claims, "scope").map(_.split(' ').filter(_.nonEmpty).toSet).getOrElse(Set.empty),
          locale      = text(claims, "locale"),
          attributes  = attributes(token)
        )
      }
  }

  private def attributes(token: VerifiedToken): Map[String, String] =
    Map("realm" -> token.realm.name)                                                                ++
      KeycloakClaimsMapper.attributeClaims.flatMap(name => text(token.claims, name).map(name -> _)) ++
      flag(token.claims, "email_verified").map("email_verified" -> _.toString)

  private def clientRolesOf(access: Map[String, AnyRef]): Map[String, Set[String]] =
    access.flatMap {
      case (client, roles: java.util.Map[?, ?]) =>
        Some(client -> rolesOf(roles.asScala.toMap.map { case (k, v) => k.toString -> v }))
      case _                                    => None
    }.filter(_._2.nonEmpty)

  private def rolesOf(access: Map[String, AnyRef]): Set[String] =
    access.get("roles") match {
      case Some(roles: java.util.Collection[?]) => roles.asScala.collect { case role: String if role.nonEmpty => role }.toSet
      case _                                    => Set.empty
    }

  private def objectClaim(claims: JWTClaimsSet, name: String): Option[Map[String, AnyRef]] =
    Either.catchNonFatal(Option(claims.getJSONObjectClaim(name))).toOption.flatten.map(_.asScala.toMap)

  private def text(claims: JWTClaimsSet, name: String): Option[String] =
    Either.catchNonFatal(Option(claims.getStringClaim(name))).toOption.flatten.map(_.trim).filter(_.nonEmpty)

  private def flag(claims: JWTClaimsSet, name: String): Option[Boolean] =
    Either.catchNonFatal(Option(claims.getBooleanClaim(name))).toOption.flatten.map(_.booleanValue)
}

/** The claims that [[dev.coilix.keycloak.KeycloakClaimsMapper]] copies to the attributes. */
object KeycloakClaimsMapper {

  /** The text claims copied to the attributes of the principal under their own names. */
  val attributeClaims: List[String] = List("email", "given_name", "family_name", "name", "sid", "azp")
}
