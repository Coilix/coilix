package dev.coilix.cqrs

import dev.coilix.common.CoilixException
import dev.coilix.common.i18n.Message

/**
 * The command bus has no single command line for the states of a command; the startup check of
 * [[dev.coilix.cqrs.Commands]] reports the same problem before any command runs.
 *
 * @param problem
 *   the message that names the command and the type of its states
 */
final class MissingCommandLineException(val problem: Message) extends CoilixException(problem.default)
