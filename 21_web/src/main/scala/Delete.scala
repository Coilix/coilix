package dev.coilix.web

import scala.annotation.StaticAnnotation

/** Serves the method as a `DELETE` endpoint at `path` after the path of its [[dev.coilix.web.HttpApi]]. */
final class Delete(val path: String = "") extends StaticAnnotation
