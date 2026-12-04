package dev.coilix.common
package registry

/** When the startup of an application initializes a [[dev.coilix.common.registry.Registry]]. */
enum RegistryPhase {

  /** Before the context is built, without beans: for registries that the building of the context reads, such as modules. */
  case Bootstrap

  /** After the context is built and before runners and servers start, with the beans of the context. */
  case Context
}
