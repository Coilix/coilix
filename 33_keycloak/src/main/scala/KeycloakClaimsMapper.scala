package dev.coilix.keycloak

import cats.syntax.all.*
import com.nimbusds.jwt.JWTClaimsSet
import dev.coilix.security.AuthenticationError
import dev.coilix.security.Principal
import scala.jdk.CollectionConverters.*

/**
 * The default [[dev.coilix.keycloak.ClaimsMapper]] for the claims of Keycloak access tokens: `sub` is the id,
 * `preferred_username` the name and `locale` the language. The roles are the realm roles (`realm_access.roles`) and the
 * roles of the client of the application (`resource_access.<clientId>.roles`); the roles of other clients are left out.
 * The attributes hold `realm` (the name of the allowed realm) and, when present, `scope`, `email`, `email_verified`,
 * `given_name`, `family_name`, `name`, `sid` and `azp`.
 *
 * @param clientId
 *   the client of the application, from `coilix.keycloak.client-id`; without it only realm roles count
 */
case class KeycloakClaimsMapper(clientId: Option[String] = None) extends ClaimsMapper {

  override def principal(token: VerifiedToken): Either[AuthenticationError, Principal] = {
    val claims = token.claims
    text(claims, "sub")
      .toRight(AuthenticationError.InvalidCredentials(
        "the token has no subject; set introspection for its realm to accept lightweight access tokens"
      ))
      .map { subject =>
        Principal(
          id         = subject,
          name       = text(claims, "preferred_username").getOrElse(subject),
          roles      = realmRoles(claims) ++ clientRoles(claims),
          locale     = text(claims, "locale"),
          attributes = attributes(token)
        )
      }
  }

  private def attributes(token: VerifiedToken): Map[String, String] =
    Map("realm" -> token.realm.name)                                                                ++
      KeycloakClaimsMapper.attributeClaims.flatMap(name => text(token.claims, name).map(name -> _)) ++
      flag(token.claims, "email_verified").map("email_verified" -> _.toString)

  private def realmRoles(claims: JWTClaimsSet): Set[String] = objectClaim(claims, "realm_access").map(rolesOf).getOrElse(Set.empty)

  private def clientRoles(claims: JWTClaimsSet): Set[String] =
    (for {
      client <- clientId
      access <- objectClaim(claims, "resource_access")
      roles  <-
        access.get(client).collect { case roles: java.util.Map[?, ?] => roles.asScala.toMap.map { case (k, v) => k.toString -> v } }
    } yield rolesOf(roles)).getOrElse(Set.empty)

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
  val attributeClaims: List[String] = List("scope", "email", "given_name", "family_name", "name", "sid", "azp")
}
