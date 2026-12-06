package dev.coilix.security

import dev.coilix.common.EitherIO

/**
 * Makes the user of the application, of any type, from the [[dev.coilix.security.Principal]] and the
 * [[dev.coilix.security.AccessContext]] of a request. Operations then receive the user instead of the principal, so they
 * do not depend on what the identity provider gives.
 *
 * The mapper is a bean, so it can read the store of users, the organization chosen by a header of the request or anything
 * else the application has, and refuse the user with a [[dev.coilix.security.UserRefusal]]:
 *
 * ```scala
 * @Component
 * final class FleetUsers(accounts: Accounts) extends PrincipalMapper[FleetUser] {
 *   override def map(principal: Principal, context: AccessContext): EitherIO[UserRefusal, FleetUser] =
 *     for {
 *       account      <- accounts.find(principal.id).toRight(UserRefusal.Forbidden(FleetMessages.noAccount.message))
 *       organization <- EitherT.fromEither[IO](account.organization(context.attribute("x-organization")))
 *     } yield FleetUser(account, organization)
 * }
 * ```
 *
 * A request calls the mapper of a type once, however many parameters of the operation take the type.
 *
 * @tparam A
 *   the type of the user of the application
 */
trait PrincipalMapper[A] {

  /** The user of the application for the principal of a request, or why there is none. */
  def map(principal: Principal, context: AccessContext): EitherIO[UserRefusal, A]
}
