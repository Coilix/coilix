package dev.coilix.i18n

import dev.coilix.annotation.Registered
import dev.coilix.context.CoilixModule

/**
 * The i18n module: a [[dev.coilix.i18n.Translator]] that shows messages in the languages of the application, from message
 * files on the classpath. `coilix.modules.i18n.enabled = false` turns it off.
 */
@Registered
object I18nModule extends CoilixModule {

  override def components: List[Class[?]] = List(classOf[I18nConfiguration])
}
