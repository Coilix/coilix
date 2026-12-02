package dev.coilix.demo
package workshop

import dev.coilix.common.i18n.Message
import dev.coilix.common.i18n.Translatable

/** Why a service job cannot be closed. */
enum ServiceJobError extends Translatable {

  /** No open job has the name. */
  case Unknown(job: String)

  /** The message of this error from [[dev.coilix.demo.workshop.WorkshopMessages]]. */
  override def text: Message =
    this match {
      case error: Unknown => WorkshopMessages.unknownJob(error)
    }
}
