package dev.coilix.entity

import cats.effect.IO
import cats.syntax.all.*

/**
 * The tree of access of the application: the ancestors of every [[dev.coilix.entity.AccessNode]]. A store calls it when it
 * writes a document to compute its [[dev.coilix.entity.Access]]; an application without a tree uses
 * [[dev.coilix.entity.AccessHierarchy.flat]], where nodes have no ancestors.
 *
 * ```scala
 * @Component
 * case class Departments(organizations: OrganizationRepository) extends AccessHierarchy {
 *   override def ancestors(node: AccessNode): IO[List[AccessNode]] = organizations.ancestorsOf(node)
 * }
 * ```
 */
trait AccessHierarchy {

  /** The ancestors of `node`, from the root of the tree to its parent; empty for a root. */
  def ancestors(node: AccessNode): IO[List[AccessNode]]

  /** The access of `entity`: its owner and participants with the paths to them. */
  final def accessOf[E <: Entity](entityType: EntityType[E, ?], entity: E): IO[Access] =
    (pathOf(entityType.owner(entity)), participantPathsOf(entityType.participants(entity))).mapN { (path, participantPaths) =>
      Access(entityType.owner(entity), path, entityType.participants(entity), participantPaths)
    }

  private def pathOf(owner: Option[AccessNode]): IO[List[AccessNode]] =
    owner.fold(IO.pure(List.empty[AccessNode]))(node => ancestors(node).map(_ :+ node))

  private def participantPathsOf(participants: Set[AccessNode]): IO[Set[AccessNode]] =
    participants.toList.traverse(participant => pathOf(Some(participant))).map(_.flatten.toSet)
}

/** The tree without ancestors. */
object AccessHierarchy {

  /** The tree where every node is a root. */
  val flat: AccessHierarchy = (_: AccessNode) => IO.pure(Nil)
}
