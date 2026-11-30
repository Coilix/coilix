package dev.coilix.security

import cats.effect.IO

/**
 * Turns the [[dev.coilix.security.Principal]] into a type of the application, such as a user with a privacy level, which
 * operations then receive instead of the principal:
 *
 * ```scala
 * @Component
 * final class FleetUsers extends PrincipalMapper[FleetUser] {
 *   override def map(principal: Principal): IO[FleetUser] =
 *     IO.pure(FleetUser(principal.id, PrivacyLevel.of(principal.attributes.get("privacy_level"))))
 * }
 * ```
 *
 * @tparam A
 *   the type of the application
 */
trait PrincipalMapper[A] {

  /** The value of the application for the principal. */
  def map(principal: Principal): IO[A]
}
