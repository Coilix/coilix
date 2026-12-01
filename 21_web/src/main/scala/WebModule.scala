package dev.coilix.web

import dev.coilix.context.CoilixModule

/** The HTTP endpoints of Coilix, switched off with `coilix.modules.web.enabled = false`. */
final class WebModule extends CoilixModule {

  override def name: String = "web"

  override def components: List[Class[?]] = List(classOf[WebConfiguration])
}
