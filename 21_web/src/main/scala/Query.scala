package dev.coilix.web

import scala.annotation.StaticAnnotation

/**
 * Takes the parameter from the query parameter with its name, or with `name`: required for a plain type, absent for `None`
 * of an `Option`, and every value for a `List`.
 */
final class Query(val name: String = "") extends StaticAnnotation
