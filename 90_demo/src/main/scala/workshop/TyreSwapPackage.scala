package dev.coilix.demo
package workshop

import dev.coilix.annotation.Registered

/** The seasonal change of the tyres, named `tyres` in the annotation instead of `tyre-swap`. */
@Registered(name = "tyres")
object TyreSwapPackage extends ServicePackage {

  override def hours: Int = 1
}
