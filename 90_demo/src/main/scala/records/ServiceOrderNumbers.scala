package dev.coilix.demo
package records

import dev.coilix.annotation.Registered
import dev.coilix.entity.Sequence

/** The numbers on the papers of service orders, counted for each workshop as the tenant. */
@Registered
object ServiceOrderNumbers extends Sequence()
