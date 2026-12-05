package dev.coilix.cqrs

/** Why a [[dev.coilix.cqrs.StateWriter]] did not save a state. */
enum WriteFailure[+E] {

  /** The stored version is not the expected one: another command saved the state in the meantime. */
  case Conflict

  /** The store failed with an error of the application. */
  case Failed(error: E)
}
