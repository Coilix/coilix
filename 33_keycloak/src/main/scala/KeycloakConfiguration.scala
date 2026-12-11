package dev.coilix.keycloak

import cats.effect.IO
import dev.coilix.annotation.Bean
import dev.coilix.annotation.ConditionalOnMissingBean
import dev.coilix.annotation.Configuration
import dev.coilix.cache.Cache
import dev.coilix.cache.Caches
import dev.coilix.common.ResourceIO
import dev.coilix.config.Environment
import dev.coilix.metrics.Metrics
import org.http4s.ember.client.EmberClientBuilder

/**
 * The beans of the keycloak module: the settings from `coilix.keycloak`, the source of the keys of the realms, the caches
 * `keycloak-keys` and `keycloak-tokens` (configured under `coilix.caches`), the verifier, the claims mapper and the
 * authenticator, and `keycloakMetrics` with the checked tokens and the durations of the requests to Keycloak. A bean of the application of type [[dev.coilix.keycloak.JwksSource]], [[dev.coilix.keycloak.TokenVerifier]] or
 * [[dev.coilix.keycloak.ClaimsMapper]] replaces the module's one.
 */
@Configuration
final class KeycloakConfiguration {

  /** The settings under `coilix.keycloak`. */
  @Bean
  def keycloakSettings(environment: Option[Environment]): KeycloakSettings =
    environment.fold(KeycloakSettings())(KeycloakSettings.from)

  /** The metrics of the tokens and requests, recording nothing without the metrics module. */
  @Bean
  def keycloakMetrics(metrics: Option[Metrics]): KeycloakMetrics =
    metrics.fold(KeycloakMetrics.none)(KeycloakMetrics(_))

  /** Reads the keys from `jwks-uri` with an Ember client that lives as long as the context. */
  @Bean
  @ConditionalOnMissingBean(Array(classOf[JwksSource]))
  def jwksSource(settings: KeycloakSettings, metrics: KeycloakMetrics): ResourceIO[UriJwksSource] =
    EmberClientBuilder.default[IO].withTimeout(settings.requestTimeout).build.map(client =>
      UriJwksSource(metrics.measured(client, KeycloakMetrics.Jwks))
    )

  /** The keys of the realms by realm name. */
  @Bean
  def realmKeyCache(caches: Caches): ResourceIO[Cache[String, RealmKeySet]] =
    caches.resource[String, RealmKeySet]("keycloak-keys")

  /** The principals of verified tokens by the digest of the token. */
  @Bean
  def authenticatedTokenCache(caches: Caches): ResourceIO[Cache[String, AuthenticatedToken]] =
    caches.resource[String, AuthenticatedToken]("keycloak-tokens", KeycloakAuthenticator.tokenOptions)

  /** The keys of the realms, read again after a rotation. */
  @Bean
  def realmKeys(cache: Cache[String, RealmKeySet], source: JwksSource, settings: KeycloakSettings): CachedRealmKeys =
    CachedRealmKeys(cache, source, settings.keysRefreshInterval)

  /** Asks the introspection endpoints of the realms about lightweight tokens with an Ember client that lives as long as the context. */
  @Bean
  @ConditionalOnMissingBean(Array(classOf[TokenIntrospector]))
  def tokenIntrospector(settings: KeycloakSettings, metrics: KeycloakMetrics): ResourceIO[HttpTokenIntrospector] =
    EmberClientBuilder.default[IO].withTimeout(settings.requestTimeout).build.map(client =>
      HttpTokenIntrospector(metrics.measured(client, KeycloakMetrics.Introspection))
    )

  /** Checks the tokens of the allowed realms. */
  @Bean
  @ConditionalOnMissingBean(Array(classOf[TokenVerifier]))
  def tokenVerifier(
    settings:     KeycloakSettings,
    keys:         RealmKeys,
    introspector: TokenIntrospector,
    metrics:      KeycloakMetrics
  ): KeycloakTokenVerifier =
    KeycloakTokenVerifier(settings, keys, introspector, metrics)

  /** Reads the principal from the claims of Keycloak. */
  @Bean
  @ConditionalOnMissingBean(Array(classOf[ClaimsMapper]))
  def claimsMapper(settings: KeycloakSettings): KeycloakClaimsMapper = KeycloakClaimsMapper(settings.clientId)

  /** The authenticator of the application, which replaces the `NoAuthenticator` of the security module. */
  @Bean
  def keycloakAuthenticator(
    verifier: TokenVerifier,
    mapper:   ClaimsMapper,
    tokens:   Cache[String, AuthenticatedToken]
  ): KeycloakAuthenticator =
    KeycloakAuthenticator(verifier, mapper, tokens)
}
