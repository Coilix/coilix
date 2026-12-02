package dev.coilix.keycloak.admin
package model

import dev.coilix.json.DecoderObject

/**
 * A user as the Admin API returns it (`UserRepresentation`). The deprecated fields `applicationRoles` and `socialLinks` are left
 * out.
 *
 * @param id
 *   the id of the user
 * @param username
 *   the user name, unique in the realm
 * @param attributes
 *   the attributes of the user profile and the unmanaged ones, by name
 * @param userProfileMetadata
 *   the description of the user profile, when asked for with `userProfileMetadata`
 * @param requiredActions
 *   the aliases of the actions the user must take at the next sign-in, such as `UPDATE_PASSWORD`
 * @param access
 *   what the signed-in client may do with the user, such as `manage`
 */
case class User(
  id:                         UserId,
  username:                   String,
  firstName:                  Option[String]              = None,
  lastName:                   Option[String]              = None,
  email:                      Option[String]              = None,
  emailVerified:              Boolean                     = false,
  enabled:                    Boolean                     = false,
  totp:                       Boolean                     = false,
  createdTimestamp:           Option[Long]                = None,
  attributes:                 Map[String, List[String]]   = Map.empty,
  userProfileMetadata:        Option[UserProfileMetadata] = None,
  self:                       Option[String]              = None,
  origin:                     Option[String]              = None,
  federationLink:             Option[String]              = None,
  serviceAccountClientId:     Option[String]              = None,
  credentials:                List[Credential]            = Nil,
  disableableCredentialTypes: List[String]                = Nil,
  requiredActions:            List[String]                = Nil,
  federatedIdentities:        List[FederatedIdentity]     = Nil,
  realmRoles:                 List[String]                = Nil,
  clientRoles:                Map[String, List[String]]   = Map.empty,
  clientConsents:             List[UserConsent]           = Nil,
  notBefore:                  Option[Int]                 = None,
  groups:                     List[String]                = Nil,
  access:                     Map[String, Boolean]        = Map.empty
) derives DecoderObject
