package dev.coilix.context
package overrides

import dev.coilix.context.BeanNameGenerator

final class PrefixedBeanNameGenerator(prefix: String, delegate: BeanNameGenerator) extends BeanNameGenerator {
  override def generate(beanClass: Class[?]): String = s"$prefix${delegate.generate(beanClass)}"
}
