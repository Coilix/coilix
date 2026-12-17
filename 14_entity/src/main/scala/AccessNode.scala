package dev.coilix.entity

/**
 * A node of the tree of access, such as an organization or a department, given by the application as the identifier of
 * the node. Coilix does not know what the nodes stand for; [[dev.coilix.entity.AccessHierarchy]] gives their ancestors.
 */
case class AccessNode(value: String)
