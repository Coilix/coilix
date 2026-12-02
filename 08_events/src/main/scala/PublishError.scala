package dev.coilix.events

import dev.coilix.common.GenericType
import dev.coilix.common.i18n.Message
import dev.coilix.common.i18n.Translatable

/**
 * A predictable reason why an event cannot be published, returned by [[dev.coilix.events.EventPublisher.tryPublish]].
 *
 * A failing listener is not a `PublishError`: its exception is thrown to the publisher.
 */
enum PublishError extends Translatable {

  /**
   * The context is closing and the publisher is not a listener.
   *
   * @param eventType
   *   the type of the refused event
   */
  case Closing(eventType: GenericType)

  /**
   * The context is closed.
   *
   * @param eventType
   *   the type of the refused event
   */
  case Closed(eventType: GenericType)

  /** The message of this error from [[dev.coilix.events.EventMessages]]; its English text is the [[message]]. */
  override def text: Message =
    this match {
      case error: Closing => EventMessages.publishClosing(error)
      case error: Closed  => EventMessages.publishClosed(error)
    }

  /** The description of this error: the English text of its message. */
  def message: String = text.default

  /** The exception that reports this error to code that throws. */
  def exception: EventBusClosedException = EventBusClosedException(message)
}
