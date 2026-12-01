package dev.coilix.web

import scala.annotation.StaticAnnotation

/** Serves the method as a `GET` endpoint at `path` after the path of its [[dev.coilix.web.HttpApi]], such as `/{vin}`. */
final class Get(val path: String = "") extends StaticAnnotation
