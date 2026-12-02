package dev.coilix.keycloak.admin
package model

import dev.coilix.json.JsonObject

/**
 * An invitation to join an organization, e-mailed to a person who has no account yet
 * (`OrganizationInvitationRepresentation`).
 *
 * @param sentDate
 *   when it was sent, in seconds since the epoch
 * @param expiresAt
 *   when it stops being valid, in seconds since the epoch
 */
case class Invitation(
  id:             String,
  organizationId: OrganizationId,
  email:          String,
  firstName:      Option[String]   = None,
  lastName:       Option[String]   = None,
  sentDate:       Option[Long]     = None,
  expiresAt:      Option[Long]     = None,
  status:         InvitationStatus = InvitationStatus.Pending
) derives JsonObject
