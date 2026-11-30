package dev.coilix.web
package garage

import dev.coilix.security.Permission
import dev.coilix.security.Role

/** The roles of the test garage: a mechanic works on vehicles, a foreman also removes them. */
enum GarageRole(override val name: String, override val permissions: Set[Permission], override val composites: Set[Role])
    extends Role {
  case Mechanic extends GarageRole("mechanic", Set.empty, Set.empty)

  case Foreman extends GarageRole("foreman", Set(Vehicles.Remove), Set(GarageRole.Mechanic))
}
