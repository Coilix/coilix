package dev.coilix.demo
package workshop

import cats.data.EitherT
import cats.effect.IO
import dev.coilix.annotation.Component
import dev.coilix.common.EitherIO
import dev.coilix.security.AccessContext
import dev.coilix.security.Principal
import dev.coilix.security.PrincipalMapper
import dev.coilix.security.UserRefusal

/**
 * Makes the [[dev.coilix.demo.workshop.WorkshopStaff]] of a request from its principal, whatever the identity provider, and
 * refuses a member of the staff who is on leave.
 */
@Component
final class WorkshopStaffMapper extends PrincipalMapper[WorkshopStaff] {
  override def map(principal: Principal, context: AccessContext): EitherIO[UserRefusal, WorkshopStaff] =
    if (WorkshopStaffMapper.onLeave.contains(principal.name))
      EitherT.leftT[IO, WorkshopStaff](UserRefusal.Forbidden(WorkshopMessages.onLeave(StaffName(principal.name))))
    else EitherT.rightT[IO, UserRefusal](WorkshopStaff(principal.name, principal.roles.contains(WorkshopRole.Foreman.name)))
}

/** The members of the staff on leave. */
object WorkshopStaffMapper {

  /** The names of the members on leave, who cannot use the service board. */
  val onLeave: Set[String] = Set("dora")
}
