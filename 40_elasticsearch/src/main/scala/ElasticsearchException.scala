package dev.coilix.elasticsearch

import dev.coilix.common.CoilixException

/** Thrown when Elasticsearch answers a request with an error that the caller cannot handle, such as a broken mapping. */
final class ElasticsearchException(val cluster: String, val request: String, val status: Int, val reason: String)
    extends CoilixException(s"Elasticsearch cluster $cluster answered $request with $status: $reason")
