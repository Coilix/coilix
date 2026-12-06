package dev.coilix.demo
package workshop

import cats.data.EitherT
import cats.effect.IO
import dev.coilix.annotation.Component
import dev.coilix.common.EitherIO
import dev.coilix.security.AccessContext
import dev.coilix.security.Permission
import dev.coilix.security.Principal
import dev.coilix.security.PrincipalMapper
import dev.coilix.security.Role
import dev.coilix.security.UserRefusal

/**
 * Makes the [[dev.coilix.demo.workshop.WorkshopStaff]] of a request from its principal, whatever the identity provider: the
 * workshop roles of the principal, the permission to close jobs for a shift lead, and a refusal for a member on leave.
 */
@Component
final class WorkshopStaffMapper extends PrincipalMapper[WorkshopStaff] {
  override def map(principal: Principal, context: AccessContext): EitherIO[UserRefusal, WorkshopStaff] =
    if (WorkshopStaffMapper.onLeave.contains(principal.name))
      EitherT.leftT[IO, WorkshopStaff](UserRefusal.Forbidden(WorkshopMessages.onLeave(StaffName(principal.name))))
    else {
      val roles: Set[Role] = WorkshopRole.values.toSet.filter(role => principal.roles.contains(role.name))
      val grants = if (WorkshopStaffMapper.shiftLeads.contains(principal.name)) Set(ServiceJobs.Close) else Set.empty[Permission]
      EitherT.rightT[IO, UserRefusal](WorkshopStaff(principal.name, roles, grants))
    }
}

/** The members of the staff on leave. */
object WorkshopStaffMapper {

  /** The names of the members on leave, who cannot use the service board. */
  val onLeave: Set[String] = Set("dora")

  /** The names of the mechanics who lead a shift and may close jobs like a foreman. */
  val shiftLeads: Set[String] = Set("erik")
}
