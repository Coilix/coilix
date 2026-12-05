package dev.coilix.cqrs

/**
 * A state read by a [[dev.coilix.cqrs.StateLoader]].
 *
 * @param state
 *   the state
 * @param version
 *   the version that the [[dev.coilix.cqrs.StateWriter]] expects when it writes the state back, `None` for a store without
 *   versions
 */
case class Loaded[+S](state: S, version: Option[Version] = None)
