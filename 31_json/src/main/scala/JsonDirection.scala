package dev.coilix.json

/** Whether a [[dev.coilix.json.JsonPlan]] is made for writing or for reading, which decides the givens it looks for. */
private[json] enum JsonDirection {

  /** Writing values as JSON. */
  case Encoding

  /** Reading values from JSON. */
  case Decoding
}
