package dev.coilix.web

import scala.annotation.StaticAnnotation

/**
 * Validates the [[dev.coilix.web.Body]] with the given `Validator` of its type before the method runs; violations answer
 * `400` with the list of violations.
 */
final class Valid extends StaticAnnotation
