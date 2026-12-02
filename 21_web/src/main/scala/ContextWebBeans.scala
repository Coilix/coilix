package dev.coilix.web

import dev.coilix.common.TypeInfo
import dev.coilix.context.ApplicationContext
import dev.coilix.i18n.Translator

/**
 * The [[dev.coilix.web.WebBeans]] of a running context.
 *
 * @param context
 *   the context
 * @param fallback
 *   the fallback converter of the application, if it has one
 * @param translator
 *   the translator of the problems
 */
case class ContextWebBeans(context: ApplicationContext, fallback: Option[FallbackErrorConverter], translator: Translator)
    extends WebBeans {

  override def bean[T: TypeInfo]: T = context.getBean[T]
}
