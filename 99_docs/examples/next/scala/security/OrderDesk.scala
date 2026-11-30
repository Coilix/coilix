package com.example
package security

import cats.effect.IO
import dev.coilix.security.Public
import dev.coilix.security.Requires
import dev.coilix.security.RolesAllowed

@RolesAllowed(ShopRole.Clerk)
trait OrderDesk {
  def find(id: String): IO[String]

  @Requires(Orders.Refund)
  def refund(id: String): IO[Unit]

  @Public
  def openingHours(): IO[String]
}
