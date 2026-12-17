package dev.coilix.common
package id

/** How an identifier was made. */
enum IdKind {

  /** From the time of creation and random bits, so identifiers sort in the order they were made. */
  case TimeOrdered

  /** From the hash of a key, so the same key always gives the same identifier. */
  case Deterministic
}
