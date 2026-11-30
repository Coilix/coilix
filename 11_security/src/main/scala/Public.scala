package dev.coilix.security

import scala.annotation.StaticAnnotation

/**
 * Marks an operation, or every operation of a type, that needs no principal; without it access is denied to requests that
 * are not authenticated. An operation with [[dev.coilix.security.RolesAllowed]] or [[dev.coilix.security.Requires]] of its
 * own is not public, even in a public type.
 */
final class Public extends StaticAnnotation
