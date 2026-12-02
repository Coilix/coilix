package dev.coilix.keycloak

import cats.data.EitherT
import cats.effect.IO
import com.nimbusds.jose.jwk.JWK
import dev.coilix.annotation.Slf4s
import dev.coilix.cache.Cache
import dev.coilix.common.EitherIO
import dev.coilix.security.AuthenticationError
import scala.concurrent.duration.FiniteDuration

/**
 * The default [[dev.coilix.keycloak.RealmKeys]]: keeps the keys of each realm in `cache`, so that concurrent requests read them
 * once. A token with a key id the kept keys do not have reads them again, at most once per `refreshInterval`, because Keycloak
 * signs with a new key after a rotation.
 *
 * @param cache
 *   the keys by the name of the realm, the cache `keycloak-keys`
 * @param source
 *   reads the keys of a realm
 * @param refreshInterval
 *   the shortest time between two reloads caused by an unknown key id
 */
@Slf4s
case class CachedRealmKeys(cache: Cache[String, RealmKeySet], source: JwksSource, refreshInterval: FiniteDuration)
    extends RealmKeys {

  override def key(realm: KeycloakRealm, keyId: String): EitherIO[AuthenticationError, JWK] =
    EitherT(loaded(realm).flatMap(found(realm, keyId, _)).handleErrorWith(unavailable(realm, _)))

  private def found(realm: KeycloakRealm, keyId: String, keys: RealmKeySet): IO[Either[AuthenticationError, JWK]] =
    keys.find(keyId) match {
      case Some(key) => IO.pure(Right(key))
      case None      => refreshed(realm, keys).map(_.find(keyId).toRight(unknown(realm, keyId)))
    }

  private def refreshed(realm: KeycloakRealm, stale: RealmKeySet): IO[RealmKeySet] =
    IO.monotonic.flatMap { now =>
      if (now - stale.loadedAt < refreshInterval) IO.pure(stale) else reloaded(realm, stale)
    }

  private def reloaded(realm: KeycloakRealm, stale: RealmKeySet): IO[RealmKeySet] =
    cache.get(realm.name).flatMap {
      case Some(current) if current.loadedAt != stale.loadedAt => IO.pure(current)
      case _                                                   => cache.invalidate(realm.name) *> loaded(realm)
    }

  private def loaded(realm: KeycloakRealm): IO[RealmKeySet] =
    cache.getOrLoad(realm.name)(fetched(realm))

  private def fetched(realm: KeycloakRealm): IO[RealmKeySet] =
    for {
      keys     <- source.load(realm)
      loadedAt <- IO.monotonic
      _        <- logF.info(s"Read ${keys.getKeys.size} keys of Keycloak realm ${realm.name}")
    } yield RealmKeySet(keys, loadedAt)

  private def unavailable(realm: KeycloakRealm, failure: Throwable): IO[Either[AuthenticationError, JWK]] =
    logF.warn(s"Could not read the keys of Keycloak realm ${realm.name} from ${realm.jwksUri}: ${failure.getMessage}").as(
      Left(AuthenticationError.Unavailable(s"the keys of realm ${realm.name} could not be read"))
    )

  private def unknown(realm: KeycloakRealm, keyId: String): AuthenticationError =
    AuthenticationError.InvalidCredentials(s"realm ${realm.name} has no key $keyId")
}
