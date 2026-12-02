package dev.coilix.common
package i18n

/**
 * Something that people may read, such as an error, with its [[dev.coilix.common.i18n.Message]] for translation. The errors
 * of Coilix implement it with keys that start with `coilix.`, so a translator, an HTTP answer or an application can show any
 * of them in the reader's language without knowing their types.
 */
trait Translatable {

  /** The message of this value: its key, arguments and English text. */
  def text: Message
}
