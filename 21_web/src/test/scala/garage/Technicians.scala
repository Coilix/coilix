package dev.coilix.web
package garage

import cats.data.EitherT
import cats.effect.IO
import cats.effect.Ref
import dev.coilix.annotation.Component
import dev.coilix.common.EitherIO
import dev.coilix.common.i18n.Message
import dev.coilix.security.AccessContext
import dev.coilix.security.Principal
import dev.coilix.security.PrincipalMapper
import dev.coilix.security.UserRefusal

/**
 * Makes a technician of a principal at the bay named by `X-Bay`; a foreman is senior, bay 13 is closed, and `calls` counts
 * the calls.
 */
@Component
final class Technicians(val calls: Ref[IO, Int]) extends PrincipalMapper[Technician] {
  override def map(principal: Principal, context: AccessContext): EitherIO[UserRefusal, Technician] =
    EitherT.liftF[IO, UserRefusal, Unit](calls.update(_ + 1)).flatMap { _ =>
      context.attribute("x-bay") match {
        case Some("13") => EitherT.leftT[IO, Technician](UserRefusal.Forbidden(Message("garage.bay.closed", "Bay 13 is closed")))
        case bay        => EitherT.rightT[IO, UserRefusal](Technician(principal.name, principal.roles("foreman"), bay))
      }
    }
}
