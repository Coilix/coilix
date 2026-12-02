package dev.coilix.common
package unrecognized

/**
 * A value from outside that no case of an open enum knows, kept as its `Other` case instead of rejected.
 *
 * @param kind
 *   the simple name of the enum, such as `EventType`
 * @param name
 *   the value as it came, such as `LOYALTY_POINTS_GRANTED`
 * @param location
 *   where it came from: the key of the configuration, the path in a JSON document or the place in the code that met it
 */
case class UnrecognizedValue(kind: String, name: String, location: String)
