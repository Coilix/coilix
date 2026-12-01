package dev.coilix.web
package garage

import dev.coilix.security.Permission
import dev.coilix.security.SecuredResource

/** The vehicles of the test garage as a secured resource. */
object Vehicles extends SecuredResource("vehicle") {
  val Remove: Permission = permission("remove")
}
