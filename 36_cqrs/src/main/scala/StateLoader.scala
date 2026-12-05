package dev.coilix.cqrs

import dev.coilix.common.EitherIO

/**
 * Reads the state under a key for the command line; the station after the key of the command.
 *
 * One loader serves every type of state of the line, so it returns the base type `B`, which the line narrows to the type of
 * the command. A store that marks removed states instead of removing them returns `None` for them.
 */
trait StateLoader[K, B, E] {

  /** The state under `key` with its version, or `None` when the key has none. */
  def load(key: K): EitherIO[E, Option[Loaded[B]]]
}
