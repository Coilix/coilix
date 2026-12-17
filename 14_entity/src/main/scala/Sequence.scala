package dev.coilix.entity

import dev.coilix.common.registry.KeyBuilder
import dev.coilix.common.registry.RegisteredObject

/**
 * A sequence of numbers, declared once in the code and annotated with `@Registered`, so that
 * [[dev.coilix.entity.RegisteredSequences]] checks that names are unique:
 *
 * ```scala
 * @Registered
 * object OrderNumbers extends Sequence(SequenceScopeKind.PerTenant)
 *
 * sequences.next(OrderNumbers)(using SequenceScope.tenant("northside"))
 * ```
 *
 * Numbers are unique within a counter and grow, but a number taken by a write that then failed is not given again, so a
 * sequence may have gaps; a numbering without gaps is a matter of the application.
 *
 * @param scope
 *   which counter a number comes from
 * @param blockSize
 *   how many numbers a replica takes from the store at once and gives out from memory; more than 1 is faster, but numbers
 *   taken by a replica that stops are lost and replicas give out numbers out of order
 * @param cluster
 *   the cluster of the store that keeps the counters
 */
abstract class Sequence(
  val scope:     SequenceScopeKind = SequenceScopeKind.PerTenant,
  val blockSize: Int               = 1,
  val cluster:   String            = EntityType.DefaultCluster
) {
  require(blockSize >= 1, s"The block size of a sequence must be at least 1, got $blockSize")

  /** The name of the sequence: its registry key, the simple name of its object in kebab case. */
  final def name: String =
    RegisteredSequences.keyOf(this).getOrElse(Sequence.keys.keyOf(RegisteredObject(getClass.getName, None).simpleName))

  /** The key of the counter in `of`, or `None` when the scope lacks the tenant or organization the sequence needs. */
  final def counterKey(of: SequenceScope): Option[String] =
    scope match {
      case SequenceScopeKind.Global          => Some(name)
      case SequenceScopeKind.PerTenant       => of.tenant.map(tenant => s"$name/$tenant")
      case SequenceScopeKind.PerOrganization => of.tenant.zip(of.organization).map((tenant, unit) => s"$name/$tenant/$unit")
    }

  override def toString: String = s"Sequence($name)"
}

/** How sequences are named. */
object Sequence {

  /** How names of sequences are built from the simple names of their objects. */
  val keys: KeyBuilder = KeyBuilder.kebabCase()
}
