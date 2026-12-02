package dev.coilix.keycloak.admin
package model

import dev.coilix.annotation.EnumName
import dev.coilix.annotation.Enumerated

/**
 * How a user belongs to an organization (`MembershipType`): `Managed` members are owned by the organization and deleted with
 * it, `Unmanaged` ones only joined it.
 */
@Enumerated
enum MembershipType {
  @EnumName("UNMANAGED") case Unmanaged
  @EnumName("MANAGED") case Managed
}
