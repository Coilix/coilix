package dev.coilix.security
package shop

import cats.effect.IO

/** Operations of the test shop with every kind of access annotation; clerks may call it unless a method says otherwise. */
@RolesAllowed(ShopRole.Clerk)
trait OrderApi {
  def find(id: String): IO[String]

  @Requires(Orders.Refund)
  def refund(id: String): IO[Unit]

  @RolesAllowed(ShopRole.Manager, ShopRole.Auditor)
  def report(): IO[String]

  @Public
  def opening(): IO[String]
}
