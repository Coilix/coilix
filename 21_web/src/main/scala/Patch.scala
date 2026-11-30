package dev.coilix.web

import scala.annotation.StaticAnnotation

/** Serves the method as a `PATCH` endpoint at `path` after the path of its [[dev.coilix.web.HttpApi]]. */
final class Patch(val path: String = "") extends StaticAnnotation
