package dev.coilix.entity

import scala.annotation.StaticAnnotation

/**
 * Marks a list of objects that is indexed as one object instead of element by element, so a query of two of its fields may
 * match them in different elements. Lists of objects are nested by default; flattening makes them cheaper to index.
 */
final class Flattened extends StaticAnnotation
