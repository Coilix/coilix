package dev.coilix.cqrs

import dev.coilix.annotation.Registered
import dev.coilix.common.registry.KeyBuilder
import dev.coilix.common.registry.Registry
import dev.coilix.common.registry.RegistryContext
import dev.coilix.common.registry.RegistryEntry
import dev.coilix.common.registry.RegistryError

/**
 * The registry of the types of commands, named in kebab case after their class, such as `rename-product`.
 *
 * At the start of a context with command lines it checks that the base type of the states of every registered command has
 * exactly one [[dev.coilix.cqrs.CommandLine]] bean, so a missing line stops the start instead of failing the first command.
 * A context without any command line does not use commands, so the commands of libraries on the classpath do not stop it.
 */
@Registered
object Commands extends Registry[CommandType[?, ?]](KeyBuilder.kebabCase()) {

  override protected def check(entries: List[RegistryEntry[CommandType[?, ?]]], context: RegistryContext): List[RegistryError] = {
    val lines = context.beans[AnyCommandLine]
    if (lines.isEmpty) Nil else entries.flatMap(entry => problemOf(entry, lines.count(_.stateBase == entry.element.stateBase)))
  }

  private def problemOf(entry: RegistryEntry[CommandType[?, ?]], lines: Int): Option[RegistryError] = {
    val stateType = entry.element.stateBase.getName
    lines match {
      case 1 => None
      case 0 => Some(RegistryError.RejectedElement(name, entry.key, CqrsMessages.missingLine(MissingLine(entry.key, stateType))))
      case _ =>
        Some(RegistryError.RejectedElement(name, entry.key, CqrsMessages.ambiguousLine(AmbiguousLine(entry.key, stateType))))
    }
  }
}
