package dev.coilix.web

import scala.annotation.StaticAnnotation

/**
 * Takes the parameter from the context of the request: the `Principal` (required, or optional as `Option[Principal]`), the
 * `AccessContext` or the [[dev.coilix.web.RequestContext]].
 */
final class Context extends StaticAnnotation
