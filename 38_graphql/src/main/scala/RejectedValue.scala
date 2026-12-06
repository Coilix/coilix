package dev.coilix.graphql

import sangria.validation.ValueCoercionViolation

/** The value of a [[dev.coilix.annotation.ValueType]] that its constructor rejected, with the reason it gave. */
private[graphql] case class RejectedValue(reason: String) extends ValueCoercionViolation(reason)
