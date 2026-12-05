package dev.coilix.cqrs

/**
 * What a command did, as the command line returns it.
 *
 * The caller turns it into its own answer: an API takes the parts it shows, a consumer of messages usually ignores it, and
 * code takes the new state from `change.after`.
 *
 * @param commandId
 *   the identifier of the run, from its [[dev.coilix.cqrs.CommandOrigin]]
 * @param key
 *   the key of the state
 * @param change
 *   the state before and after the command
 * @param outcome
 *   the outcome after the [[dev.coilix.cqrs.OutcomeEnricher]]
 */
case class Processed[K, S, +O](commandId: String, key: K, change: Change[S], outcome: O)
