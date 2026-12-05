package dev.coilix.cqrs

import scala.reflect.ClassTag
import scala.reflect.TypeTest

/**
 * The base type `B` of the states of a command line and the type `S` of the states of one command, with the test that narrows
 * a loaded `B` to `S`.
 *
 * The compiler derives it for concrete types, so a command only names its types. The command bus finds the line of a command
 * by the class of `B`.
 */
case class StateType[B, S <: B](base: ClassTag[B], test: TypeTest[B, S]) {

  /** The state as an `S`, or `None` when it is another type of `B`. */
  def narrow(state: B): Option[S] = test.unapply(state).map(narrowed => narrowed)
}

/** Derives state types. */
object StateType {

  /** The state type from the class of `B` and the test of `S`. */
  given derived[B, S <: B](using base: ClassTag[B], test: TypeTest[B, S]): StateType[B, S] = StateType(base, test)
}
