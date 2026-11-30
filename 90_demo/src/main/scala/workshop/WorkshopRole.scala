package dev.coilix.demo
package workshop

import dev.coilix.security.Permission
import dev.coilix.security.Role

/** The roles of the workshop staff in the identity provider: a mechanic reads the jobs, a foreman also closes them. */
enum WorkshopRole(override val name: String, override val permissions: Set[Permission], override val composites: Set[Role])
    extends Role {

  /** Works on the jobs. */
  case Mechanic extends WorkshopRole("mechanic", Set(ServiceJobs.Read), Set.empty)

  /** Leads the mechanics and closes finished jobs. */
  case Foreman extends WorkshopRole("foreman", Set(ServiceJobs.Close), Set(WorkshopRole.Mechanic))
}
