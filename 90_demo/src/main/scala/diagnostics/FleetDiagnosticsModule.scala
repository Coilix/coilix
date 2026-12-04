package dev.coilix.demo
package diagnostics

import dev.coilix.annotation.Registered
import dev.coilix.context.CoilixModule

/**
 * An optional module of the demo, found in the registry [[dev.coilix.context.CoilixModules]] as `fleet-diagnostics`.
 *
 * The demo scans only its `access`, `vehicle` and `workshop` packages, so [[dev.coilix.demo.diagnostics.FleetScan]] becomes a
 * bean through this module. `--coilix.modules.fleet-diagnostics.enabled=false` leaves it out.
 */
@Registered
object FleetDiagnosticsModule extends CoilixModule {

  override def components: List[Class[?]] = List(classOf[FleetScan])
}
