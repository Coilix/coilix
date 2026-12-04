package dev.coilix.context
package modules

import dev.coilix.annotation.Registered

@Registered
object SampleModule extends CoilixModule {
  override def components: List[Class[?]] = List(classOf[SampleService])
}
