package dev.coilix.demo
package records

import cats.effect.IO
import dev.coilix.entity.AccessHierarchy
import dev.coilix.entity.AccessNode

/**
 * The tree of access of the workshops: every workshop belongs to the group, so a document of a workshop is also found on the
 * path of the group. Fleet operators are outside the group.
 *
 * @param group
 *   the root of the tree
 * @param workshops
 *   the workshops of the group
 */
case class WorkshopTree(group: AccessNode, workshops: Set[AccessNode]) extends AccessHierarchy {

  override def ancestors(node: AccessNode): IO[List[AccessNode]] =
    IO.pure(if (workshops.contains(node)) List(group) else Nil)
}
