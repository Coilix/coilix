package dev.coilix.security

import dev.coilix.context.CoilixModule

/** The security model of Coilix, switched off with `coilix.modules.security.enabled = false`. */
final class SecurityModule extends CoilixModule {

  override def name: String = "security"

  override def components: List[Class[?]] = List(classOf[SecurityConfiguration])
}
