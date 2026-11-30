package dev.coilix.web

import scala.annotation.StaticAnnotation

/**
 * Takes the parameter from the variable of the path with its name, or with `name`, decoded by a
 * [[dev.coilix.web.ParamDecoder]]; a path variable without such a parameter does not compile.
 */
final class Path(val name: String = "") extends StaticAnnotation
