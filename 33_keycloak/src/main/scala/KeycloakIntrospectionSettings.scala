package dev.coilix.keycloak

import dev.coilix.config.valuetype.Secret

/**
 * How the application asks Keycloak about lightweight access tokens of a realm, under
 * `coilix.keycloak.realms.<name>.introspection`. A lightweight token has no subject, roles or audience, so Keycloak's token
 * introspection gives them; the client must be in the audience of the tokens, for example through an audience mapper.
 *
 * ```yaml
 * coilix.keycloak.realms.shop:
 *   issuer: https://login.example.com/realms/shop
 *   introspection:
 *     client-id: orders-api
 *     client-secret: ${ORDERS_API_SECRET}
 * ```
 *
 * @param clientId
 *   the confidential client that asks
 * @param clientSecret
 *   its secret
 * @param uri
 *   the introspection endpoint; without it `<issuer>/protocol/openid-connect/token/introspect`
 */
case class KeycloakIntrospectionSettings(clientId: String, clientSecret: Secret, uri: Option[String] = None)
