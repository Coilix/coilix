package com.example
package processing

import cats.effect.IO
import dev.coilix.annotation.Repository
import java.util.concurrent.atomic.AtomicReference

@Repository
final class SearchIndex {
  private val documents = AtomicReference(List.empty[String])

  def bulk(orders: List[String]): IO[List[(String, Throwable)]] =
    IO {
      val (drafts, accepted) = orders.partition(_.endsWith("-draft"))
      documents.getAndUpdate(_ ++ accepted)
      drafts.map(draft => draft -> DraftOrderException(draft))
    }

  def indexed: List[String] = documents.get
}
