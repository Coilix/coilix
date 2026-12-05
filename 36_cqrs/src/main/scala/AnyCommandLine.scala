package dev.coilix.cqrs

/**
 * A command line of any type, as the [[dev.coilix.cqrs.CommandBus]] collects them from the context; every implementation is
 * a [[dev.coilix.cqrs.CommandLine]].
 */
trait AnyCommandLine {

  /** The class of the base type of the states of the line, by which the bus finds the line of a command. */
  def stateBase: Class[?]
}
