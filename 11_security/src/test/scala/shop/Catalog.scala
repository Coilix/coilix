package dev.coilix.security
package shop

import cats.effect.IO

/** A public type with one method that needs a permission. */
@Public
trait Catalog {
  def browse(): IO[String]

  @Requires(Orders.Read)
  def orders(): IO[String]
}
