package dev.coilix.entity

/**
 * Who a document belongs to, computed when it is written and kept in the document, so that queries filter by it without
 * looking up the tree.
 *
 * @param owner
 *   the node that owns the document
 * @param path
 *   the nodes from the root of the tree to the owner, the owner included
 * @param participants
 *   other nodes that take part in the document, such as a carrier of an order
 * @param participantPaths
 *   the nodes from the root of the tree to every participant, the participants included
 */
case class Access(
  owner:            Option[AccessNode],
  path:             List[AccessNode],
  participants:     Set[AccessNode],
  participantPaths: Set[AccessNode]
)
