package dev.coilix.cqrs

/** What a [[dev.coilix.cqrs.CreateCommand]] does when its key already has a state. */
enum OnExist {

  /** Fails with [[dev.coilix.cqrs.CommandErrors.alreadyExists]]. */
  case Abort

  /** Updates the state with [[dev.coilix.cqrs.CreateCommand.update]]. */
  case UpdateIfExist

  /** Replaces the state with a new one from [[dev.coilix.cqrs.CreateCommand.create]]. */
  case Replace
}
