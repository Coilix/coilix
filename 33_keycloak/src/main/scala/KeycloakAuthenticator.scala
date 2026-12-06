package dev.coilix.keycloak

import cats.data.EitherT
import cats.effect.IO
import dev.coilix.cache.Cache
import dev.coilix.cache.CacheOptions
import dev.coilix.common.EitherIO
import dev.coilix.security.AuthenticationError
import dev.coilix.security.Authenticator
import dev.coilix.security.BearerToken
import dev.coilix.security.Credentials
import dev.coilix.security.Principal
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.time.Duration
import java.time.Instant
import java.util.Base64
import scala.concurrent.duration.DurationLong
import scala.concurrent.duration.FiniteDuration

/**
 * The [[dev.coilix.security.Authenticator]] of the keycloak module, which replaces the `NoAuthenticator` of the security module:
 * checks a bearer token with `verifier`, turns it into a principal with `mapper` and keeps the principal in `tokens` until the
 * token expires, so a token is verified once. The cache is keyed by the SHA-256 digest of the token, not by the token.
 *
 * @param verifier
 *   checks the tokens
 * @param mapper
 *   turns verified tokens into principals
 * @param tokens
 *   the principals by the digest of their tokens, the cache `keycloak-tokens`
 */
case class KeycloakAuthenticator(verifier: TokenVerifier, mapper: ClaimsMapper, tokens: Cache[String, AuthenticatedToken])
    extends Authenticator {

  override def authenticate(credentials: Credentials): EitherIO[AuthenticationError, Principal] =
    credentials match {
      case BearerToken(token) => authenticated(token, KeycloakAuthenticator.digest(token))
      case other              => EitherT.leftT(AuthenticationError.InvalidCredentials(s"Keycloak checks only bearer tokens, not $other"))
    }

  private def authenticated(token: String, key: String): EitherIO[AuthenticationError, Principal] =
    EitherT.liftF(tokens.get(key)).flatMap {
      case Some(known) => EitherT.rightT(known.principal)
      case None        => verified(token, key)
    }

  private def verified(token: String, key: String): EitherIO[AuthenticationError, Principal] =
    for {
      checked   <- verifier.verify(token)
      principal <- EitherT.fromEither[IO](mapper.principal(checked))
      now       <- EitherT.liftF(IO.realTimeInstant)
      _         <- EitherT.liftF(tokens.put(key, AuthenticatedToken(principal, KeycloakAuthenticator.remaining(now, checked.expiresAt))))
    } yield principal
}

/** The cache options and the key of [[dev.coilix.keycloak.KeycloakAuthenticator]]. */
object KeycloakAuthenticator {

  /** The options of the cache `keycloak-tokens`: each principal is kept for its own time to live. */
  val tokenOptions: CacheOptions[String, AuthenticatedToken] =
    CacheOptions[String, AuthenticatedToken](timeToLive = token => Some(token.timeToLive))

  /** The cache key of `token`: its SHA-256 digest in Base64. */
  def digest(token: String): String =
    Base64.getUrlEncoder.withoutPadding.encodeToString(
      MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8))
    )

  private def remaining(now: Instant, expiresAt: Instant): FiniteDuration =
    Duration.between(now, expiresAt).toMillis.max(0L).millis
}
