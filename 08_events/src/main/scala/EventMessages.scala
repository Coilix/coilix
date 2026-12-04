package dev.coilix.events

import dev.coilix.annotation.Registered
import dev.coilix.common.i18n.MessageCatalog
import dev.coilix.common.i18n.MessageTemplate

/** The messages of [[dev.coilix.events.EventListenerError]] and [[dev.coilix.events.PublishError]], with keys under `coilix.events`. */
@Registered
object EventMessages extends MessageCatalog("coilix.events") {

  /** The message of [[dev.coilix.events.EventListenerError.OverloadedMethod]]. */
  val overloadedMethod: MessageTemplate[EventListenerError.OverloadedMethod] =
    MessageTemplate[EventListenerError.OverloadedMethod](
      "@EventListener methods of bean '%s' are overloaded as %s. Give each listener method its own name, because the name identifies the listener in logs and in the configuration"
    )(_.beanName, _.method)

  /** The message of [[dev.coilix.events.EventListenerError.InvalidMethod]]. */
  val invalidMethod: MessageTemplate[EventListenerError.InvalidMethod] =
    MessageTemplate[EventListenerError.InvalidMethod]("@EventListener method %s of bean '%s' %s")(_.method, _.beanName, _.problem)

  /** The message of [[dev.coilix.events.EventListenerError.UndeclaredEventType]]. */
  val undeclaredEventType: MessageTemplate[EventListenerError.UndeclaredEventType] =
    MessageTemplate[EventListenerError.UndeclaredEventType](
      "ApplicationEventListener bean '%s' does not declare the type of its events"
    )(_.beanName)

  /** The message of [[dev.coilix.events.EventListenerError.UnknownEventType]]. */
  val unknownEventType: MessageTemplate[EventListenerError.UnknownEventType] =
    MessageTemplate[EventListenerError.UnknownEventType](
      "%s receives events of type %s, which is not known at runtime. Use a concrete event type, for example by extending ApplicationEventListener with a type argument in a class instead of a lambda"
    )(_.listener, _.eventType.toString)

  /** The message of [[dev.coilix.events.PublishError.Closing]]. */
  val publishClosing: MessageTemplate[PublishError.Closing] =
    MessageTemplate[PublishError.Closing]("Cannot publish an event of type %s, the context is closing")(_.eventType.toString)

  /** The message of [[dev.coilix.events.PublishError.Closed]]. */
  val publishClosed: MessageTemplate[PublishError.Closed] =
    MessageTemplate[PublishError.Closed]("Cannot publish an event of type %s, the context is closed")(_.eventType.toString)
}
