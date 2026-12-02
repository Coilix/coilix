package dev.coilix.keycloak.admin

import dev.coilix.config.valuetype.Secret

/** How an Admin API client signs in to the token endpoint of its realm. `toString` never shows a secret. */
enum AdminGrant {

  /** The client credentials grant of a confidential client with a service account. */
  case ClientCredentials(clientId: String, clientSecret: Secret)

  /** The password grant of a user, through a public client or a confidential one with `clientSecret`. */
  case Password(clientId: String, username: String, password: Secret, clientSecret: Option[Secret])

  /** The client that signs in. */
  def clientId: String

  /** The form fields of a new token. */
  def tokenForm: List[(String, String)] =
    this match {
      case ClientCredentials(client, secret)                  =>
        List("grant_type" -> "client_credentials", "client_id" -> client, "client_secret" -> secret.value)
      case Password(client, username, password, confidential) =>
        List("grant_type" -> "password", "client_id" -> client, "username" -> username, "password" -> password.value) ++
          confidential.map(secret => "client_secret" -> secret.value)
    }

  /** The form fields that exchange `refreshToken` for a new token. */
  def refreshForm(refreshToken: String): List[(String, String)] =
    List("grant_type" -> "refresh_token", "client_id" -> clientId, "refresh_token" -> refreshToken) ++ clientSecret.map(secret =>
      "client_secret" -> secret.value
    )

  private def clientSecret: Option[Secret] =
    this match {
      case ClientCredentials(_, secret) => Some(secret)
      case Password(_, _, _, secret)    => secret
    }
}
