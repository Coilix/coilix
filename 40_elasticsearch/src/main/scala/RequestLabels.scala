package dev.coilix.elasticsearch

/**
 * What a request is for, written into the metrics of the cluster.
 *
 * @param entity
 *   the name of the entity type, or `none` for a request outside a repository
 * @param operation
 *   the operation, such as `get`, `search`, `index` or `bulk`
 */
case class RequestLabels(entity: String, operation: String)

/** Labels of requests outside repositories. */
object RequestLabels {

  /** The entity of a request outside a repository. */
  val NoEntity: String = "none"

  /** The labels of a request of `operation` outside a repository. */
  def raw(operation: String): RequestLabels = RequestLabels(NoEntity, operation)
}
