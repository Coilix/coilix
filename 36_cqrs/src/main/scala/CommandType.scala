package dev.coilix.cqrs

import scala.reflect.ClassTag

/**
 * Describes a type of command in the registry [[dev.coilix.cqrs.Commands]], under a name that stays when the command is sent
 * as a message or scheduled. The companion object of the command extends it:
 *
 * ```scala
 * @Registered
 * object RenameProduct extends CommandType[RenameProduct, ShopRecord]
 * ```
 *
 * @tparam C
 *   the class of the command
 * @tparam B
 *   the base type of the states of the command, whose command line the startup looks for
 */
abstract class CommandType[C <: AnyCommand, B](using command: ClassTag[C], state: ClassTag[B]) {

  /** The class of the command. */
  def commandClass: Class[?] = command.runtimeClass

  /** The class of the base type of the states of the command. */
  def stateBase: Class[?] = state.runtimeClass
}
