package dev.coilix.processing

import scala.concurrent.duration.FiniteDuration

/**
 * Which states a tick of a [[dev.coilix.processing.StatefulProcessor]] removes without calling `onTick`, for example sessions
 * nobody has touched for a day.
 *
 * @param removable
 *   whether the state, idle for the duration since it was last stored, is removed
 */
case class StateRetention[-S](removable: (S, FiniteDuration) => Boolean)

/** Common retentions. */
object StateRetention {

  /** Keeps every state until a step removes it. */
  val keepAll: StateRetention[Any] = StateRetention((_, _) => false)

  /** Removes the states idle for `idle` or longer. */
  def removeIdle(idle: FiniteDuration): StateRetention[Any] = StateRetention((_, since) => since >= idle)
}
