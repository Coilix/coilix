package dev.coilix.cqrs

/** What a command did to the state under its key. */
enum ChangeKind {

  /** The key had no state before the command and has one after it. */
  case Created

  /** The key had a state and the command changed it. */
  case Updated

  /** The key had a state and the command removed it. */
  case Deleted

  /** The state stayed as it was, also when the key had no state before and after the command. */
  case NoChange
}
