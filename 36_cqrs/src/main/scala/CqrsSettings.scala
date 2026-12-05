package dev.coilix.cqrs

import dev.coilix.config.Environment

/**
 * The settings of the command line under `coilix.cqrs`.
 *
 * @param conflictRetry
 *   the retries after a conflict for callers and commands without their own, under `coilix.cqrs.conflict-retry`
 */
case class CqrsSettings(conflictRetry: ConflictRetry = ConflictRetry())

/** Reads the settings. */
object CqrsSettings {

  /** The path of the settings. */
  val path: String = "coilix.cqrs"

  /** The settings from the configuration, with the defaults for missing keys. */
  def from(environment: Environment): CqrsSettings =
    environment.get[CqrsSettings](path).getOrElse(CqrsSettings())
}
