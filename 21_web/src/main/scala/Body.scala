package dev.coilix.web

import scala.annotation.StaticAnnotation

/** Takes the parameter from the body of the request, read by a [[dev.coilix.web.BodyReader]]. */
final class Body extends StaticAnnotation
