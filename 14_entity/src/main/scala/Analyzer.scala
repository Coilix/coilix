package dev.coilix.entity

import scala.annotation.StaticAnnotation

/**
 * Chooses the analyzer of a field searched by its words:
 *
 * ```scala
 * case class Part(sku: String, @Text @Analyzer(Analyzer.English) description: String, @Text @Analyzer("polish") note: String)
 * ```
 *
 * The name is a constant of [[dev.coilix.entity.Analyzer$]] for the analyzers built into the store, or a literal for one
 * defined in the index or added by a plugin, such as `polish`.
 */
final class Analyzer(name: String) extends StaticAnnotation

/** The analyzers built into the store, for [[dev.coilix.entity.Analyzer]]. */
object Analyzer {

  /** Words split by the Unicode rules and lowercased; the default of text fields. */
  inline val Standard = "standard"

  /** Words split at every character that is not a letter, lowercased. */
  inline val Simple = "simple"

  /** Words split at white space, as they are. */
  inline val Whitespace = "whitespace"

  /** Like [[dev.coilix.entity.Analyzer.Simple]], without English stop words. */
  inline val Stop = "stop"

  /** The whole value as one term. */
  inline val Keyword = "keyword"

  /** English words reduced to their stems, without stop words. */
  inline val English = "english"

  /** German words reduced to their stems, without stop words. */
  inline val German = "german"

  /** French words reduced to their stems, without stop words. */
  inline val French = "french"

  /** Spanish words reduced to their stems, without stop words. */
  inline val Spanish = "spanish"

  /** Italian words reduced to their stems, without stop words. */
  inline val Italian = "italian"

  /** Czech words reduced to their stems, without stop words. */
  inline val Czech = "czech"
}
