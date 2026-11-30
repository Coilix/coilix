package dev.coilix.web

import scala.annotation.StaticAnnotation

/** Takes the parameter from the request header `name`, required unless the parameter is an `Option`. */
final class Header(val name: String) extends StaticAnnotation
