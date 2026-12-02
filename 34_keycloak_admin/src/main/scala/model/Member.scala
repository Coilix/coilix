package dev.coilix.keycloak.admin
package model

import dev.coilix.json.JsonObject

/**
 * A user as a member of an organization (`MemberRepresentation`).
 *
 * @param createdTimestamp
 *   when the user was created, in milliseconds since the epoch
 */
case class Member(
  id:               UserId,
  username:         String,
  email:            Option[String]            = None,
  firstName:        Option[String]            = None,
  lastName:         Option[String]            = None,
  emailVerified:    Boolean                   = false,
  enabled:          Boolean                   = true,
  createdTimestamp: Option[Long]              = None,
  attributes:       Map[String, List[String]] = Map.empty,
  membershipType:   MembershipType            = MembershipType.Unmanaged
) derives JsonObject
