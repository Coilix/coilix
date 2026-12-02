package dev.coilix.keycloak.admin
package model

import dev.coilix.json.EncoderObject

/**
 * A user to create (`UserRepresentation` of `POST /users`). Fields left empty are not sent.
 *
 * @param username
 *   the user name, unique in the realm
 * @param credentials
 *   the initial password
 * @param groups
 *   the paths of the groups the user joins, such as `/staff/parts`
 * @param requiredActions
 *   the aliases of the actions the user must take at the first sign-in
 */
case class NewUser(
  username:        String,
  email:           Option[String]            = None,
  firstName:       Option[String]            = None,
  lastName:        Option[String]            = None,
  enabled:         Boolean                   = true,
  emailVerified:   Boolean                   = false,
  attributes:      Map[String, List[String]] = Map.empty,
  credentials:     List[PasswordCredential]  = Nil,
  groups:          List[String]              = Nil,
  requiredActions: List[String]              = Nil
) derives EncoderObject
