package dev.coilix.entity

/** What a write did to a document. */
enum ChangeKind {

  /** The document was written for the first time. */
  case Created

  /** The document was changed. */
  case Updated

  /** The document was removed. */
  case Deleted
}
