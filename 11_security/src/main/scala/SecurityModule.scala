package dev.coilix.security

import dev.coilix.annotation.Registered
import dev.coilix.context.CoilixModule

/** The security model of Coilix, switched off with `coilix.modules.security.enabled = false`. */
@Registered
object SecurityModule extends CoilixModule {

  override def components: List[Class[?]] = List(classOf[SecurityConfiguration])
}
