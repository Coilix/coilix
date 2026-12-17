package dev.coilix.entity

import scala.annotation.StaticAnnotation

/**
 * Marks a text field of an entity that is searched by its words, such as a description, instead of compared as a whole;
 * its whole value is still compared through the subfield `keyword`.
 *
 * ```scala
 * case class Part(sku: String, @Text description: String)
 * ```
 */
final class Text extends StaticAnnotation
