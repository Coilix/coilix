package dev.coilix.keycloak.admin
package model

import dev.coilix.annotation.EnumName
import dev.coilix.annotation.Enumerated

/** Whether an invitation to an organization can still be accepted (`Status`). */
@Enumerated
enum InvitationStatus {
  @EnumName("PENDING") case Pending
  @EnumName("EXPIRED") case Expired
}
