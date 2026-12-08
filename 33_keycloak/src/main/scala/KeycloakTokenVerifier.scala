package dev.coilix.keycloak

import cats.data.EitherT
import cats.effect.IO
import cats.syntax.all.*
import com.nimbusds.jose.crypto.factories.DefaultJWSVerifierFactory
import com.nimbusds.jose.jwk.AsymmetricJWK
import com.nimbusds.jose.jwk.JWK
import com.nimbusds.jose.jwk.KeyUse
import com.nimbusds.jwt.JWTClaimsSet
import com.nimbusds.jwt.SignedJWT
import dev.coilix.common.EitherIO
import dev.coilix.security.AuthenticationError
import java.time.Instant
import scala.concurrent.duration.FiniteDuration
import scala.jdk.CollectionConverters.*

/**
 * The default [[dev.coilix.keycloak.TokenVerifier]]. The `iss` claim, read before the signature is checked, only chooses one of
 * `realms` by exact match, so a token of any other issuer is refused before any key is read. Then it checks the algorithm, the
 * signature with the key of the realm named by `kid`, `exp` (required) and `nbf` with `clockSkew`, and the audience of the
 * realm.
 *
 * @param realms
 *   the allowed realms
 * @param keys
 *   the keys of the realms
 * @param algorithms
 *   the allowed signature algorithms
 * @param clockSkew
 *   how far the clocks may differ
 * @param introspector
 *   completes lightweight tokens
 * @param metrics
 *   counts the checked tokens by realm and result
 */
case class KeycloakTokenVerifier(
  realms:       List[KeycloakRealm],
  keys:         RealmKeys,
  algorithms:   Set[JwsAlgorithm],
  clockSkew:    FiniteDuration,
  introspector: TokenIntrospector,
  metrics:      KeycloakMetrics = KeycloakMetrics.none
) extends TokenVerifier {

  override def verify(token: String): EitherIO[AuthenticationError, VerifiedToken] =
    EitherT(checked(token).value.flatTap(result => metrics.checked(realmName(token, result), resultOf(result))))

  private def realmName(token: String, result: Either[AuthenticationError, VerifiedToken]): String =
    result.fold(
      _ =>
        parsed(token)
          .flatMap(claimsOf)
          .flatMap(realmOf)
          .fold(_ => KeycloakMetrics.UnknownRealm, _.name),
      _.realm.name
    )

  private def resultOf(result: Either[AuthenticationError, VerifiedToken]): String =
    result match {
      case Right(_)                                 => "valid"
      case Left(_: AuthenticationError.Unavailable) => "unavailable"
      case Left(_)                                  => "invalid"
    }

  private def checked(token: String): EitherIO[AuthenticationError, VerifiedToken] =
    for {
      jwt       <- EitherT.fromEither[IO](parsed(token))
      claims    <- EitherT.fromEither[IO](claimsOf(jwt))
      realm     <- EitherT.fromEither[IO](realmOf(claims))
      keyId     <- EitherT.fromEither[IO](keyIdOf(jwt))
      key       <- keys.key(realm, keyId)
      _         <- EitherT.fromEither[IO](signed(jwt, key))
      now       <- EitherT.liftF(IO.realTimeInstant)
      expiresAt <- EitherT.fromEither[IO](timely(claims, now))
      complete  <- completed(realm, token, claims)
      _         <- EitherT.fromEither[IO](addressed(realm, complete))
    } yield VerifiedToken(realm, complete, expiresAt)

  private def completed(realm: KeycloakRealm, token: String, claims: JWTClaimsSet): EitherIO[AuthenticationError, JWTClaimsSet] =
    (Option(claims.getSubject), realm.introspection) match {
      case (None, Some(endpoint)) => introspector.introspect(endpoint, token).subflatMap(sameIssuer(realm, _))
      case _                      => EitherT.rightT(claims)
    }

  private def sameIssuer(realm: KeycloakRealm, claims: JWTClaimsSet): Either[AuthenticationError, JWTClaimsSet] =
    Either.cond(Option(claims.getIssuer).contains(realm.issuer), claims, invalid("the introspected token has another issuer"))

  private def parsed(token: String): Either[AuthenticationError, SignedJWT] =
    Either.catchNonFatal(SignedJWT.parse(token)).leftMap(_ => invalid("the token is not a signed JWT"))

  private def claimsOf(jwt: SignedJWT): Either[AuthenticationError, JWTClaimsSet] =
    Either.catchNonFatal(jwt.getJWTClaimsSet).leftMap(_ => invalid("the claims of the token cannot be read"))

  private def realmOf(claims: JWTClaimsSet): Either[AuthenticationError, KeycloakRealm] =
    Option(claims.getIssuer)
      .flatMap(issuer => realms.find(_.issuer == issuer))
      .toRight(invalid("the token is not issued by an allowed realm"))

  private def keyIdOf(jwt: SignedJWT): Either[AuthenticationError, String] = {
    val algorithm = jwt.getHeader.getAlgorithm.getName
    if (!algorithms.exists(_.jwsName == algorithm)) Left(invalid(s"the algorithm $algorithm is not allowed"))
    else Option(jwt.getHeader.getKeyID).toRight(invalid("the token names no key"))
  }

  private def signed(jwt: SignedJWT, key: JWK): Either[AuthenticationError, Unit] =
    key match {
      case public: AsymmetricJWK if !Option(key.getKeyUse).contains(KeyUse.ENCRYPTION) => verified(jwt, public)
      case _ => Left(invalid("the key of the token cannot check signatures"))
    }

  private def verified(jwt: SignedJWT, key: AsymmetricJWK): Either[AuthenticationError, Unit] =
    Either
      .catchNonFatal(jwt.verify(KeycloakTokenVerifier.verifiers.createJWSVerifier(jwt.getHeader, key.toPublicKey)))
      .toOption
      .filter(identity)
      .toRight(invalid("the signature of the token is not valid"))
      .void

  private def timely(claims: JWTClaimsSet, now: Instant): Either[AuthenticationError, Instant] =
    for {
      expiresAt <- Option(claims.getExpirationTime).map(_.toInstant).toRight(invalid("the token has no expiry"))
      _         <- Either.cond(!expiresAt.plusMillis(clockSkew.toMillis).isBefore(now), (), invalid("the token expired"))
      _         <- Either.cond(
                     notBefore(claims).forall(!_.minusMillis(clockSkew.toMillis).isAfter(now)),
                     (),
                     invalid("the token is not valid yet")
                   )
    } yield expiresAt

  private def notBefore(claims: JWTClaimsSet): Option[Instant] = Option(claims.getNotBeforeTime).map(_.toInstant)

  private def addressed(realm: KeycloakRealm, claims: JWTClaimsSet): Either[AuthenticationError, Unit] =
    realm.audience match {
      case Some(audience) if !audiences(claims).contains(audience) => Left(invalid(s"the token is not meant for $audience"))
      case _                                                       => Right(())
    }

  private def audiences(claims: JWTClaimsSet): List[String] = Option(claims.getAudience).toList.flatMap(_.asScala)

  private def invalid(reason: String): AuthenticationError = AuthenticationError.InvalidCredentials(reason)
}

/** Builds [[dev.coilix.keycloak.KeycloakTokenVerifier]] from the settings. */
object KeycloakTokenVerifier {

  private val verifiers: DefaultJWSVerifierFactory = DefaultJWSVerifierFactory()

  /**
   * The verifier of the realms, algorithms and clock skew of `settings`, completing lightweight tokens with `introspector` and
   * counting the checked tokens in `metrics`.
   */
  def apply(
    settings:     KeycloakSettings,
    keys:         RealmKeys,
    introspector: TokenIntrospector,
    metrics:      KeycloakMetrics
  ): KeycloakTokenVerifier =
    KeycloakTokenVerifier(settings.allowedRealms, keys, settings.algorithms.toSet, settings.clockSkew, introspector, metrics)
}
