package dev.coilix.keycloak.admin
package model

import dev.coilix.annotation.EnumName
import dev.coilix.annotation.Enumerated

/**
 * What a resource server does with requests (`PolicyEnforcementMode`): `Enforcing` denies those no policy grants, `Permissive`
 * grants those no policy covers, `Disabled` grants all.
 */
@Enumerated
enum PolicyEnforcementMode {
  @EnumName("ENFORCING") case Enforcing
  @EnumName("PERMISSIVE") case Permissive
  @EnumName("DISABLED") case Disabled
}
