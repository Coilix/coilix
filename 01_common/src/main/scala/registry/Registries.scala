package dev.coilix.common
package registry

/**
 * The registry of all registries: every registry that is an object annotated with `@Registered`, named by its simple name
 * starting with a small letter. The startup of an application calls `initPhase` on it in both phases.
 */
object Registries extends RegistryGroup(KeyBuilder.lowerCamel) {

  override def phase: RegistryPhase = RegistryPhase.Bootstrap
}
