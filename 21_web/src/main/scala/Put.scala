package dev.coilix.web

import scala.annotation.StaticAnnotation

/** Serves the method as a `PUT` endpoint at `path` after the path of its [[dev.coilix.web.HttpApi]]. */
final class Put(val path: String = "") extends StaticAnnotation
