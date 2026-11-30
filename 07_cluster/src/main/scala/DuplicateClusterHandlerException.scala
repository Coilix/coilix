package dev.coilix.cluster

import dev.coilix.common.CoilixException

/** Thrown at startup when two beans handle the same [[dev.coilix.cluster.ClusterEndpoint]]. */
final class DuplicateClusterHandlerException(endpoint: String, handlers: List[String])
    extends CoilixException(s"The cluster endpoint $endpoint has several handlers: ${handlers.mkString(", ")}")
