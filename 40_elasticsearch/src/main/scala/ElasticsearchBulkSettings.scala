package dev.coilix.elasticsearch

/**
 * How bulk writes are split into requests.
 *
 * @param maxDocuments
 *   the most documents of one request
 * @param maxBytes
 *   the most bytes of the documents of one request
 * @param parallelism
 *   how many requests of one bulk write are sent at the same time
 */
case class ElasticsearchBulkSettings(maxDocuments: Int = 1000, maxBytes: Long = 5L * 1024 * 1024, parallelism: Int = 4)
