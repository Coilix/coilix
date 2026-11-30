package dev.coilix.web

import scala.annotation.StaticAnnotation

/** Serves the method as a `POST` endpoint at `path` after the path of its [[dev.coilix.web.HttpApi]]. */
final class Post(val path: String = "") extends StaticAnnotation
