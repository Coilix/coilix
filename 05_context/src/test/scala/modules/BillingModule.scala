package dev.coilix.context
package modules

import dev.coilix.annotation.Registered

@Registered
object BillingModule extends CoilixModule {
  override def components: List[Class[?]] = Nil
}
