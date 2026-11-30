package dev.coilix.cluster
package cache

import java.util.UUID

final case class InvalidateCache(user: UUID, reason: String) derives ClusterCodec
