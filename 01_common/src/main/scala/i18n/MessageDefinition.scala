package dev.coilix.common
package i18n

/**
 * A message as the code defines it, before any value is known: its key and its English text with named placeholders such as
 * `{path}`. A [[dev.coilix.common.i18n.MessageCatalog]] lists its definitions, so the message files of a language can be
 * generated from them and checked against them.
 */
trait MessageDefinition {

  /** The key of the message in the message files, such as `coilix.config.missing`. */
  def key: String

  /** The English text with a placeholder for each argument, such as `Missing configuration '{path}'`. */
  def template: String

  /** The names of the placeholders of [[template]], in their order. */
  def placeholders: List[String]
}
