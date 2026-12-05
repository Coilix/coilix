package dev.coilix.cqrs

import dev.coilix.annotation.Registered
import dev.coilix.context.CoilixModule

/** Adds the beans of [[dev.coilix.cqrs.CqrsConfiguration]]; `coilix.modules.cqrs.enabled = false` switches it off. */
@Registered
object CqrsModule extends CoilixModule {

  override def components: List[Class[?]] = List(classOf[CqrsConfiguration])
}
