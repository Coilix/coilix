package dev.coilix.demo
package workshop

import dev.coilix.annotation.Registered
import dev.coilix.common.i18n.MessageCatalog
import dev.coilix.common.i18n.MessageTemplate

/** The messages of the service board, with keys under `workshop`, translated in `messages_pl.properties` and `messages_en.properties`. */
@Registered
object WorkshopMessages extends MessageCatalog("workshop") {

  /** The number of open jobs, with its plural form chosen by `count`. */
  val openJobs: MessageTemplate[JobCount] = MessageTemplate[JobCount]("%s open jobs")(_.count.toString)

  /** The refusal of a member of the staff on leave by [[dev.coilix.demo.workshop.WorkshopStaffMapper]]. */
  val onLeave: MessageTemplate[StaffName] = MessageTemplate[StaffName]("%s is on leave")(_.name)

  /** The message of [[dev.coilix.demo.workshop.ServiceJobError.Unknown]]. */
  val unknownJob: MessageTemplate[ServiceJobError.Unknown] =
    MessageTemplate[ServiceJobError.Unknown]("No open service job %s")(_.job)
}
