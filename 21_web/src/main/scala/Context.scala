package dev.coilix.web

import scala.annotation.StaticAnnotation

/**
 * Takes the parameter from the context of the request: the `Principal` (required, or optional as `Option[Principal]`), the
 * `AccessContext`, the [[dev.coilix.web.RequestContext]], or the principal as a type `A` of the application (also as
 * `Option[A]`), made by the [[dev.coilix.security.PrincipalMapper]] bean of `A`, which the startup requires.
 */
final class Context extends StaticAnnotation
