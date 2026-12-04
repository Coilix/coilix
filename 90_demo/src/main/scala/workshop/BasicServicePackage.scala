package dev.coilix.demo
package workshop

import dev.coilix.annotation.Registered

/** The yearly service: oil, filters and a check of the brakes. */
@Registered
object BasicServicePackage extends ServicePackage {

  override def hours: Int = 2
}
