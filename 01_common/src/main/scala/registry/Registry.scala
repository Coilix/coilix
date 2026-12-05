package dev.coilix.common
package registry

import cats.effect.IO
import java.util.concurrent.atomic.AtomicReference
import scala.reflect.ClassTag

/**
 * A registry of elements of type `E`: the objects annotated with `@Registered` that are an `E`, from the whole classpath,
 * and the elements in [[dev.coilix.common.registry.Registry.declaredElements]]. Each element has a key built by the
 * [[dev.coilix.common.registry.KeyBuilder]] from the simple name of its class, or given in the annotation, and the keys
 * match the pattern of the key builder and are unique.
 *
 * ```scala
 * object Topics extends Registry[TopicSettings[?]](KeyBuilder.kebabCase())
 *
 * @Registered
 * object OrderEvents extends TopicSettings[OrderEvent]
 *
 * Topics.get("order-events")
 * ```
 *
 * The startup of an application calls [[dev.coilix.common.registry.Registry.init]] on every registry of
 * [[dev.coilix.common.registry.Registries]] in its [[dev.coilix.common.registry.RegistryPhase]], with the configuration and
 * the beans that filters use, and does not start when a registry has errors. Used before that, for example in a test
 * without a context, a registry loads itself without filters, and throws a
 * [[dev.coilix.common.registry.RegistryException]] when it has errors.
 *
 * @param keyBuilder
 *   how the registry names its elements
 */
abstract class Registry[E](val keyBuilder: KeyBuilder)(using val elementType: ClassTag[E]) {

  private val loaded: AtomicReference[Option[List[RegistryEntry[E]]]] = AtomicReference(None)

  /** The name of the registry in messages and in [[dev.coilix.common.registry.Registries]]: its simple name, such as `topics`. */
  def name: String = KeyBuilder.lowerCamel.keyOf(RegisteredObject(getClass.getName, None).simpleName)

  /** When the startup initializes the registry; by default after the context is built. */
  def phase: RegistryPhase = RegistryPhase.Context

  /** Elements without the annotation, such as objects compiled without the Coilix compiler plugin, named by their class. */
  protected def declaredElements: List[E] = Nil

  /** Which elements stay in the registry, besides the [[dev.coilix.common.registry.RegistryFilter]] beans; by default all. */
  protected def loadFilter(context: RegistryContext): E => Boolean = _ => true

  /**
   * Checks the loaded entries against the context, such as whether the beans the elements need are there; by default accepts
   * them. The errors stop [[dev.coilix.common.registry.Registry.init]] together, as one
   * [[dev.coilix.common.registry.RegistryException]].
   */
  protected def check(entries: List[RegistryEntry[E]], context: RegistryContext): List[RegistryError] = Nil

  /** Loads the registry for the context and keeps the result, or fails with a [[dev.coilix.common.registry.RegistryException]]. */
  def init(context: RegistryContext): IO[Unit] =
    IO.blocking(RegistryLoader.load(this, context).flatMap(entries => checked(entries, context))).flatMap(
      _.fold(errors => IO.raiseError(RegistryException(errors)), entries => IO(keep(entries)))
    )

  /** The entries, sorted by key. */
  def entries: List[RegistryEntry[E]] = loaded.get().getOrElse(loadOutsideApplication())

  /** The elements, sorted by key. */
  def all: List[E] = entries.map(_.element)

  /** The keys, sorted. */
  def keys: List[String] = entries.map(_.key)

  /** The element with the key. */
  def get(key: String): Option[E] = entries.find(_.key == key).map(_.element)

  /**
   * The element with the key.
   *
   * @throws RegistryException
   *   when no element has the key
   */
  def getUnsafe(key: String): E =
    get(key).getOrElse(throw RegistryException(List(RegistryError.MissingKey(name, key))))

  /** Whether an element has the key. */
  def contains(key: String): Boolean = entries.exists(_.key == key)

  /** The key of the element, when it is in the registry. */
  def keyOf(element: E): Option[String] = entries.find(_.element == element).map(_.key)

  private[registry] def declared: List[E] = declaredElements

  private[registry] def filterOf(context: RegistryContext): E => Boolean = loadFilter(context)

  private def loadOutsideApplication(): List[RegistryEntry[E]] =
    RegistryLoader.load(this, RegistryContext.empty).fold(
      errors  => throw RegistryException(errors),
      entries => {
        loaded.compareAndSet(None, Some(entries))
        loaded.get().getOrElse(entries)
      }
    )

  private def checked(
    entries: List[RegistryEntry[E]],
    context: RegistryContext
  ): Either[List[RegistryError], List[RegistryEntry[E]]] =
    check(entries, context) match {
      case Nil    => Right(entries)
      case errors => Left(errors)
    }

  private def keep(entries: List[RegistryEntry[E]]): Unit = loaded.set(Some(entries))
}
