package dev.coilix.demo
package workshop

import dev.coilix.security.Permission
import dev.coilix.security.SecuredResource

/** The service jobs of the workshop as a secured resource: reading them and closing a finished job. */
object ServiceJobs extends SecuredResource("service-job") {

  /** Reading the open jobs. */
  val Read: Permission = permission("read")

  /** Closing a finished job. */
  val Close: Permission = permission("close")
}
