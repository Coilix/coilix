package dev.coilix.keycloak.admin
package model

import dev.coilix.annotation.EnumName
import dev.coilix.annotation.Enumerated

/** What a partial import did with one resource. */
@Enumerated
enum ImportAction {
  @EnumName("ADDED") case Added
  @EnumName("SKIPPED") case Skipped
  @EnumName("OVERWRITTEN") case Overwritten
}
