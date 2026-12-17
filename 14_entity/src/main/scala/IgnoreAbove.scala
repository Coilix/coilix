package dev.coilix.entity

import scala.annotation.StaticAnnotation

/**
 * Keeps keywords longer than `length` characters in the document without indexing them, so that a long value does not fail
 * the write:
 *
 * ```scala
 * case class Part(@IgnoreAbove(512) url: String)
 * ```
 */
final class IgnoreAbove(length: Int) extends StaticAnnotation
