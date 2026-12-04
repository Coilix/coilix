package dev.coilix.boot

import dev.coilix.annotation.Registered
import dev.coilix.common.i18n.MessageCatalog
import dev.coilix.common.i18n.MessageTemplate

/** The messages of [[dev.coilix.boot.StartupError]], with keys under `coilix.boot`. */
@Registered
object StartupMessages extends MessageCatalog("coilix.boot") {

  /** The message of [[dev.coilix.boot.StartupError.NotABootApplication]]. */
  val notABootApplication: MessageTemplate[StartupError.NotABootApplication] =
    MessageTemplate[StartupError.NotABootApplication]("%s is not annotated with @CoilixApplication")(_.applicationClass.getName)

  /** The message of [[dev.coilix.boot.StartupError.ConflictingEffectInterpreters]]. */
  val conflictingEffectInterpreters: MessageTemplate[StartupError.ConflictingEffectInterpreters] =
    MessageTemplate[StartupError.ConflictingEffectInterpreters](
      "Modules %s each create beans made by effects. Disable all but one with coilix.modules.<name>.enabled = false"
    )(_.modules.mkString(", "))

  /** The message of [[dev.coilix.boot.StartupError.UnmatchedBeanReplacement]]. */
  val unmatchedBeanReplacement: MessageTemplate[StartupError.UnmatchedBeanReplacement] =
    MessageTemplate[StartupError.UnmatchedBeanReplacement](
      "No discovered bean to replace for %s. Replace a type that the application defines, or add the bean instead of replacing it"
    )(_.types.mkString(", "))

  /** The message of [[dev.coilix.boot.StartupError.CollectedComponentConflict]]. */
  val collectedComponentConflict: MessageTemplate[StartupError.CollectedComponentConflict] =
    MessageTemplate[StartupError.CollectedComponentConflict](
      "Class %s is marked with @%s, which a module collects, so it cannot be a bean too. Remove its component annotation"
    )(_.componentClass.getName, _.annotations)

  /** The message of [[dev.coilix.boot.StartupError.CollectedComponentRequired]]. */
  val collectedComponentRequired: MessageTemplate[StartupError.CollectedComponentRequired] =
    MessageTemplate[StartupError.CollectedComponentRequired](
      "Bean '%s' requires '%s', which is marked with @%s and collected by a module, so it is not a bean. Inject the module bean that manages it instead"
    )(_.beanName, _.componentClass.getName, _.annotations)

  /** The message of [[dev.coilix.boot.StartupError.InvalidRegistries]]. */
  val invalidRegistries: MessageTemplate[StartupError.InvalidRegistries] =
    MessageTemplate[StartupError.InvalidRegistries]("Registries cannot be loaded: %s")(_.errors.map(_.text.default).mkString("; "))
}
