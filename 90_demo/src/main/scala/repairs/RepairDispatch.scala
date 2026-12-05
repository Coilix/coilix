package dev.coilix.demo
package repairs

import dev.coilix.cqrs.CommandOrigin

/**
 * The context of the effects of the repair commands.
 *
 * @param origin
 *   the origin of the command, from which follow-up commands take theirs
 */
case class RepairDispatch(origin: CommandOrigin)
