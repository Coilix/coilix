package dev.coilix.common
package registry

import dev.coilix.annotation.Slf4s

/** Loads the entries of a [[dev.coilix.common.registry.Registry]]: registered and declared elements, keys, filters and checks. */
@Slf4s
private[registry] object RegistryLoader {

  private case class Candidate[E](element: E, className: String, simpleName: String, name: Option[String])

  def load[E](registry: Registry[E], context: RegistryContext): Either[List[RegistryError], List[RegistryEntry[E]]] = {
    val candidates = registered(registry, context.classLoader) ++ registry.declared.map(declared)
    val keyed      = candidates.map(candidate => keyedOf(registry, candidate))
    val invalid    = keyed.collect { case Left(error) => error }
    val accepted   = keyed.collect { case Right(entry) => entry }.filter(accepts(registry, context))
    val duplicates = duplicatesOf(registry, accepted)
    if (invalid.isEmpty && duplicates.isEmpty) Right(accepted.map(_._1).sortBy(_.key)) else Left(invalid ++ duplicates)
  }

  private def registered[E](registry: Registry[E], classLoader: ClassLoader): List[Candidate[E]] =
    RegisteredObjects.all(classLoader).flatMap(found => candidateOf(registry, found, classLoader))

  private def candidateOf[E](registry: Registry[E], found: RegisteredObject, classLoader: ClassLoader): Option[Candidate[E]] =
    RegisteredObjects.instanceOf(found, classLoader) match {
      case Right(instance) =>
        registry.elementType.unapply(instance).map(element => Candidate(element, found.binaryName, found.simpleName, found.name))
      case Left(error)     =>
        log.warn(s"Skipping the registered object ${found.binaryName}, which cannot be loaded: $error")
        None
    }

  private def declared[E](element: E): Candidate[E] = {
    val className = element.getClass.getName
    Candidate(element, className, RegisteredObject(className, None).simpleName, None)
  }

  private def keyedOf[E](registry: Registry[E], candidate: Candidate[E]): Either[RegistryError, (RegistryEntry[E], String)] = {
    val key = candidate.name.getOrElse(registry.keyBuilder.keyOf(candidate.simpleName))
    if (registry.keyBuilder.accepts(key)) Right(RegistryEntry(key, candidate.element) -> candidate.className)
    else Left(RegistryError.InvalidKey(registry.name, key, registry.keyBuilder.pattern.regex, candidate.className))
  }

  private def accepts[E](registry: Registry[E], context: RegistryContext): ((RegistryEntry[E], String)) => Boolean = {
    val filters = context.beans[RegistryFilter[?]]
    val own     = registry.filterOf(context)
    (entry, _) => own(entry.element) && filters.forall(filter => accepted(filter, entry.key, entry.element))
  }

  private def accepted[F](filter: RegistryFilter[F], key: String, element: Any): Boolean =
    filter.elementType.unapply(element).forall(filter.accepts(key, _))

  private def duplicatesOf[E](registry: Registry[E], entries: List[(RegistryEntry[E], String)]): List[RegistryError] =
    entries.groupBy(_._1.key).toList.sortBy(_._1).collect {
      case (key, same) if same.size > 1 => RegistryError.DuplicateKey(registry.name, key, same.map(_._2).sorted)
    }
}
