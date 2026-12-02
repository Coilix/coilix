package dev.coilix.keycloak.admin
package model

import dev.coilix.annotation.EnumName
import dev.coilix.annotation.Enumerated

/** The outcome of evaluating a policy or a permission (`DecisionEffect`). */
@Enumerated
enum DecisionEffect {
  @EnumName("PERMIT") case Permit
  @EnumName("DENY") case Deny
}
