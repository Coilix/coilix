package dev.coilix.context

import dev.coilix.annotation.Registered
import dev.coilix.common.i18n.MessageCatalog
import dev.coilix.common.i18n.MessageTemplate

/** The messages of [[dev.coilix.context.ContextError]], with keys under `coilix.context`. */
@Registered
object ContextMessages extends MessageCatalog("coilix.context") {

  /** The message of [[dev.coilix.context.ContextError.MissingBean]]: its description. */
  val missingBean: MessageTemplate[ContextError.MissingBean] =
    MessageTemplate[ContextError.MissingBean]("%s")(_.description)

  /** The message of [[dev.coilix.context.ContextError.AmbiguousBean]]. */
  val ambiguousBean: MessageTemplate[ContextError.AmbiguousBean] =
    MessageTemplate[ContextError.AmbiguousBean]("Multiple beans of type %s: %s. Use @Primary or @Qualifier.")(
      _.requested.toString,
      _.candidates.mkString(", ")
    )

  /** The message of [[dev.coilix.context.ContextError.CircularDependency]]. */
  val circularDependency: MessageTemplate[ContextError.CircularDependency] =
    MessageTemplate[ContextError.CircularDependency]("Circular dependency detected among: %s")(_.beanNames.mkString(", "))

  /** The message of [[dev.coilix.context.ContextError.InvalidDependency]]: its description. */
  val invalidDependency: MessageTemplate[ContextError.InvalidDependency] =
    MessageTemplate[ContextError.InvalidDependency]("%s")(_.description)

  /** The message of [[dev.coilix.context.ContextError.EffectfulBeans]]. */
  val effectfulBeans: MessageTemplate[ContextError.EffectfulBeans] =
    MessageTemplate[ContextError.EffectfulBeans](
      "Beans %s are created or initialized by effects, which the synchronous context builder does not run. Start the application with an effect module, such as CoilixIOApp from coilix-boot"
    )(error => EffectfulBeanException.beans(error.definitions))

  /** The message of [[dev.coilix.context.ContextError.CreationFailed]]: the message of its failure. */
  val creationFailed: MessageTemplate[ContextError.CreationFailed] =
    MessageTemplate[ContextError.CreationFailed]("%s")(error => Option(error.failure.getMessage).getOrElse(error.failure.toString))
}
