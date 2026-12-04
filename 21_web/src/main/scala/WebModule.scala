package dev.coilix.web

import dev.coilix.annotation.Registered
import dev.coilix.context.CoilixModule

/** The HTTP endpoints of Coilix, switched off with `coilix.modules.web.enabled = false`. */
@Registered
object WebModule extends CoilixModule {

  override def components: List[Class[?]] = List(classOf[WebConfiguration])
}
