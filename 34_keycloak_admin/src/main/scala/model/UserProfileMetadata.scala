package dev.coilix.keycloak.admin
package model

import dev.coilix.json.DecoderObject

/** The attributes and groups of the user profile as they apply to one user (`UserProfileMetadata`). */
case class UserProfileMetadata(
  attributes: List[UserProfileAttributeMetadata] = Nil,
  groups:     List[UserProfileGroupMetadata]     = Nil
) derives DecoderObject
