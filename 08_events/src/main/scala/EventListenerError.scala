package dev.coilix.events

import dev.coilix.common.GenericType
import dev.coilix.common.i18n.Message
import dev.coilix.common.i18n.Translatable

/**
 * A predictable reason why a bean cannot receive events, returned when the event bus looks for the listeners of a bean.
 *
 * The event bus is the top layer of this check: it fails the start of the context with the
 * [[dev.coilix.events.EventListenerError.exception]] of the first error.
 */
enum EventListenerError extends Translatable {

  /**
   * Several `@EventListener` methods of a bean have the same name.
   *
   * @param beanName
   *   the bean
   * @param method
   *   the shared method name
   */
  case OverloadedMethod(beanName: String, method: String)

  /**
   * An `@EventListener` method cannot be called with an event, for example because it takes two parameters.
   *
   * @param beanName
   *   the bean
   * @param method
   *   the method name
   * @param problem
   *   what is wrong, such as `must return Unit, not int`
   */
  case InvalidMethod(beanName: String, method: String, problem: String)

  /**
   * An [[dev.coilix.events.ApplicationEventListener]] does not declare the type of its events.
   *
   * @param beanName
   *   the bean
   */
  case UndeclaredEventType(beanName: String)

  /**
   * A listener receives events of a type that is not known at runtime, such as a type variable.
   *
   * @param listener
   *   describes the listener, such as `@EventListener method onOrder of bean 'mailer'`
   * @param eventType
   *   the type of the events
   */
  case UnknownEventType(listener: String, eventType: GenericType)

  /** The message of this error from [[dev.coilix.events.EventMessages]]; its English text is the [[message]]. */
  override def text: Message =
    this match {
      case error: OverloadedMethod    => EventMessages.overloadedMethod(error)
      case error: InvalidMethod       => EventMessages.invalidMethod(error)
      case error: UndeclaredEventType => EventMessages.undeclaredEventType(error)
      case error: UnknownEventType    => EventMessages.unknownEventType(error)
    }

  /** The description of this error: the English text of its message. */
  def message: String = text.default

  /** The exception that reports this error to code that throws. */
  def exception: InvalidEventListenerException = InvalidEventListenerException(message)
}

/** Descriptions of listeners used in the messages of [[dev.coilix.events.EventListenerError]]. */
object EventListenerError {

  /** Describes an `@EventListener` method. */
  def methodLabel(beanName: String, method: String): String = s"@EventListener method $method of bean '$beanName'"

  /** Describes an [[dev.coilix.events.ApplicationEventListener]] bean. */
  def traitLabel(beanName: String): String = s"ApplicationEventListener bean '$beanName'"
}
