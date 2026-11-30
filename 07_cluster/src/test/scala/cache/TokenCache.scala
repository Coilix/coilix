package dev.coilix.cluster
package cache

import dev.coilix.annotation.Component
import java.util.UUID
import java.util.concurrent.atomic.AtomicReference

@Component
final class TokenCache {
  private val entries = AtomicReference(List.empty[(UUID, String, Int)])

  def invalidate(user: UUID, from: Int): Int = entries.updateAndGet(_ :+ (user, "invalidated", from)).size

  def forget(user: UUID, from: Int): Unit = entries.getAndUpdate(_ :+ (user, "forgotten", from)): Unit

  def all: List[(UUID, String, Int)] = entries.get
}
