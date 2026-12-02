package dev.coilix.keycloak.admin
package model

import dev.coilix.annotation.EnumName
import dev.coilix.annotation.Enumerated

/** Whether a policy grants when its rule holds (`Positive`) or when it does not (`Negative`) (`Logic`). */
@Enumerated
enum PolicyLogic {
  @EnumName("POSITIVE") case Positive
  @EnumName("NEGATIVE") case Negative
}
