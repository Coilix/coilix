package dev.coilix.context

import dev.coilix.common.CoilixException
import dev.coilix.common.ResourceIO

/**
 * Thrown when a context with beans created by effects, such as `IO[A]` or `ResourceIO[A]`, or with lifecycle methods that
 * return effects, such as `IO[Unit]`, is built by an interpreter that cannot run them.
 *
 * @param definitions
 *   the effectful beans, in creation order
 */
final class EffectfulBeanException(val definitions: List[BeanDefinition])
    extends CoilixException(EffectfulBeanException.message(definitions))

/** The message of [[dev.coilix.context.EffectfulBeanException]]. */
object EffectfulBeanException {

  /** The effectful beans of `definitions`, each with its effect type or effectful lifecycle methods. */
  def beans(definitions: List[BeanDefinition]): String = definitions.map(describe).mkString(", ")

  private def message(definitions: List[BeanDefinition]): String =
    ContextMessages.effectfulBeans(ContextError.EffectfulBeans(definitions)).default

  private def describe(definition: BeanDefinition): String =
    definition.result.declaredType.fold(withLifecycle(definition))(effectType => s"'${definition.beanName}' ($effectType)")

  private def withLifecycle(definition: BeanDefinition): String = {
    val methods = (definition.lifecycle.effectfulInit ++ definition.lifecycle.effectfulDestroy).map(_.getName).distinct
    s"'${definition.beanName}' (lifecycle methods ${methods.mkString(", ")})"
  }
}
