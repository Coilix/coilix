package dev.coilix.keycloak.admin
package model

import dev.coilix.json.EncoderObject

/**
 * A change of a user (`UserRepresentation` of `PUT /users/{user-id}`). Keycloak keeps every field the change leaves empty; a
 * set `attributes` replaces all attributes of the user profile.
 */
case class UserChange(
  username:        Option[String]                    = None,
  email:           Option[String]                    = None,
  firstName:       Option[String]                    = None,
  lastName:        Option[String]                    = None,
  enabled:         Option[Boolean]                   = None,
  emailVerified:   Option[Boolean]                   = None,
  attributes:      Option[Map[String, List[String]]] = None,
  requiredActions: Option[List[RequiredActionAlias]] = None
) derives EncoderObject
