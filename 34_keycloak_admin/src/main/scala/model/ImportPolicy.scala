package dev.coilix.keycloak.admin
package model

import dev.coilix.annotation.EnumName
import dev.coilix.annotation.Enumerated
import dev.coilix.json.JsonObject

/** What a partial import does with a resource that exists already (`ifResourceExists`). */
@Enumerated
enum ImportPolicy derives JsonObject {
  @EnumName("SKIP") case Skip
  @EnumName("OVERWRITE") case Overwrite
  @EnumName("FAIL") case Fail
}
