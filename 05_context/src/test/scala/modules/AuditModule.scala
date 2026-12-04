package dev.coilix.context
package modules

import dev.coilix.annotation.Registered

@Registered
object AuditModule extends CoilixModule {
  override def components: List[Class[?]] = Nil
}
