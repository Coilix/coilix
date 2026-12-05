package dev.coilix.cqrs

/**
 * A registered command whose states have no [[dev.coilix.cqrs.CommandLine]] in the context.
 *
 * @param command
 *   the key of the command in [[dev.coilix.cqrs.Commands]]
 * @param stateType
 *   the class of the states of the command
 */
case class MissingLine(command: String, stateType: String)
