package dev.coilix.diagnostics

import dev.coilix.annotation.Registered
import dev.coilix.context.CoilixModule

/**
 * Adds the health of the application and the checks of its threads. `coilix-diagnostics` comes with `coilix-boot`, and it can
 * be disabled with `coilix.modules.diagnostics.enabled = false`.
 */
@Registered
object DiagnosticsModule extends CoilixModule {

  override def components: List[Class[?]] = List(classOf[DiagnosticsConfiguration])
}
