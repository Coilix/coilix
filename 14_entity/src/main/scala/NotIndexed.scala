package dev.coilix.entity

import scala.annotation.StaticAnnotation

/** Marks a field of an entity that is kept in the document and read back, but that queries cannot compare. */
final class NotIndexed extends StaticAnnotation
