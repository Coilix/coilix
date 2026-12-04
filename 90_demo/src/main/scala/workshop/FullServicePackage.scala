package dev.coilix.demo
package workshop

import dev.coilix.annotation.Registered

/** The basic service with the fluids, the spark plugs and a diagnostic scan of every module. */
@Registered
object FullServicePackage extends ServicePackage {

  override def hours: Int = 5
}
