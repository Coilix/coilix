package dev.coilix.cqrs

/**
 * A command of any type, for code that handles commands without their types, such as an
 * [[dev.coilix.cqrs.AccessGuard]] or the effects that send follow-up commands.
 */
trait AnyCommand {

  /** The name of the command in logs and metrics, by default the simple name of its class. */
  def commandName: String = getClass.getSimpleName

  /** The class of the base type of the states of the command, which picks its command line. */
  def stateBase: Class[?]
}
