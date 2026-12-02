package dev.coilix.keycloak.admin

import dev.coilix.config.valuetype.Secret
import scala.concurrent.duration.DurationInt
import scala.concurrent.duration.FiniteDuration

/**
 * The settings of one Admin API client under `coilix.keycloak.admin.clients.<name>`. The client signs in with the client
 * credentials grant when `client-secret` is set without `username`, and with the password grant when `username` and `password`
 * are set.
 *
 * @param url
 *   the address of Keycloak, such as `https://login.example.com`, without `/admin`
 * @param realm
 *   the realm the client signs in to; the realms it manages are chosen per call
 * @param clientId
 *   the client that signs in, such as a confidential client with a service account
 * @param clientSecret
 *   the secret of a confidential client
 * @param username
 *   the user of the password grant
 * @param password
 *   the password of the password grant
 * @param requestTimeout
 *   how long one request may take
 * @param tokenRefreshMargin
 *   how long before its expiry the access token is replaced
 */
case class AdminClientSettings(
  url:                String,
  realm:              String         = "master",
  clientId:           String         = "admin-cli",
  clientSecret:       Option[Secret] = None,
  username:           Option[String] = None,
  password:           Option[Secret] = None,
  requestTimeout:     FiniteDuration = 30.seconds,
  tokenRefreshMargin: FiniteDuration = 10.seconds
) {

  /** The grant the client signs in with, or what is missing for one. */
  def grant: Either[String, AdminGrant] =
    (username, password, clientSecret) match {
      case (Some(user), Some(secret), confidential) => Right(AdminGrant.Password(clientId, user, secret, confidential))
      case (Some(_), None, _)                       => Left("username is set without password")
      case (None, Some(_), _)                       => Left("password is set without username")
      case (None, None, Some(secret))               => Right(AdminGrant.ClientCredentials(clientId, secret))
      case (None, None, None)                       => Left("neither client-secret nor username and password are set")
    }
}
