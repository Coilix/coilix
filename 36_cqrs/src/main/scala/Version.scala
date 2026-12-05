package dev.coilix.cqrs

/**
 * The version of a stored state, which a store checks when it writes the state back, so that two commands changing the same
 * state at once do not lose a change.
 *
 * @param value
 *   the version in the form of the store, such as a number or a sequence number with a term
 */
case class Version(value: String)
