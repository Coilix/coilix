package dev.coilix.web

import dev.coilix.common.TypeInfo
import dev.coilix.i18n.Translator

/** The beans that endpoints made by [[dev.coilix.web.HttpEndpoints]] look up while they answer. */
trait WebBeans {

  /** The bean of type `T`, such as an error converter. */
  def bean[T: TypeInfo]: T

  /** The fallback converter of the application, if it has one. */
  def fallback: Option[FallbackErrorConverter]

  /** The translator of the problems, [[dev.coilix.i18n.Translator.untranslated]] without the `i18n` module. */
  def translator: Translator
}
