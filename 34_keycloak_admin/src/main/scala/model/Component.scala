package dev.coilix.keycloak.admin
package model

import dev.coilix.json.JsonObject

/**
 * A component of a realm, such as an LDAP user federation, one of its mappers, a key provider or a client registration policy
 * (`ComponentRepresentation`). A new component has no id.
 *
 * @param providerId
 *   the implementation, such as `ldap`, `rsa-generated` or `user-attribute-ldap-mapper`
 * @param providerType
 *   the kind, such as `org.keycloak.storage.UserStorageProvider` or `org.keycloak.keys.KeyProvider`
 * @param parentId
 *   the realm id, or the id of the component a mapper belongs to
 * @param config
 *   the settings, each a list of values as Keycloak keeps them
 */
case class Component(
  id:           Option[String]            = None,
  name:         String,
  providerId:   String,
  providerType: String,
  parentId:     Option[String]            = None,
  subType:      Option[String]            = None,
  config:       Map[String, List[String]] = Map.empty
) derives JsonObject
