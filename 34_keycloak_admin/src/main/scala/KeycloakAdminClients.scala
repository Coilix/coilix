package dev.coilix.keycloak.admin

import cats.effect.IO
import cats.syntax.all.*
import dev.coilix.common.ResourceIO
import dev.coilix.config.ConfigurationException
import dev.coilix.keycloak.KeycloakMetrics
import org.http4s.Uri
import org.http4s.ember.client.EmberClientBuilder

/**
 * The Admin API clients of `coilix.keycloak.admin.clients` by name.
 *
 * @param clients
 *   the clients by their names
 */
case class KeycloakAdminClients(clients: Map[String, KeycloakAdminClient]) {

  /** The names of the clients, sorted. */
  def names: List[String] = clients.keys.toList.sorted

  /** The client named `name`; throws [[dev.coilix.keycloak.admin.NoSuchKeycloakAdminClientException]] without one. */
  def client(name: String): KeycloakAdminClient =
    clients.getOrElse(name, throw NoSuchKeycloakAdminClientException(name, names))

  /** The client named `default`. */
  def default: KeycloakAdminClient = client("default")
}

/** Creates [[dev.coilix.keycloak.admin.KeycloakAdminClients]] from the settings. */
object KeycloakAdminClients {

  /**
   * A client for each entry of `settings`, each on its own Ember client with the request timeout of its settings, closed with
   * the resource. A client without a usable grant or address stops the start with a
   * [[dev.coilix.config.ConfigurationException]].
   */
  def resource(settings: KeycloakAdminSettings, metrics: KeycloakMetrics = KeycloakMetrics.none): ResourceIO[KeycloakAdminClients] =
    settings.clients.toList.traverse((name, client) => created(name, client, metrics).map(name -> _)).map(all =>
      KeycloakAdminClients(all.toMap)
    )

  private def created(name: String, settings: AdminClientSettings, metrics: KeycloakMetrics): ResourceIO[KeycloakAdminClient] =
    for {
      base   <- IO.fromEither(baseOf(name, settings)).toResource
      grant  <- IO.fromEither(settings.grant.leftMap(problem => invalid(name, problem))).toResource
      http   <- EmberClientBuilder.default[IO].withTimeout(settings.requestTimeout).build
      tokens <- RefreshingAdminTokens.of(name, base, settings, grant, http, metrics).toResource
    } yield HttpKeycloakAdminClient(name, base, http, tokens, metrics)

  private def baseOf(name: String, settings: AdminClientSettings): Either[ConfigurationException, Uri] =
    Uri.fromString(settings.url.stripSuffix("/")).leftMap(_ => invalid(name, s"url '${settings.url}' is not an address"))

  private def invalid(name: String, problem: String): ConfigurationException =
    ConfigurationException(s"Keycloak admin client $name in coilix.keycloak.admin.clients: $problem")
}
