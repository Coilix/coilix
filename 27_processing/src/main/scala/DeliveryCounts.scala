package dev.coilix.processing

import cats.effect.IO
import cats.effect.Ref

/**
 * How many times the elements of a shard that are not done yet came from its source, kept across restarts of the worker.
 *
 * An element is counted when it comes and forgotten when it is done, so only elements that failed and come back after a
 * restart are remembered.
 */
case class DeliveryCounts(counts: Ref[IO, Map[String, Int]]) {

  /** Counts a delivery of the element and returns its number, from 1. */
  def delivered(elementId: String): IO[Int] =
    counts.modify { current =>
      val delivery = current.getOrElse(elementId, 0) + 1
      (current.updated(elementId, delivery), delivery)
    }

  /** Forgets the element, which is done. */
  def settled(elementId: String): IO[Unit] = counts.update(_ - elementId)

  /** How many elements are remembered. */
  def size: IO[Int] = counts.get.map(_.size)
}

/** Creates delivery counts. */
object DeliveryCounts {

  /** Counts with no element. */
  def create: IO[DeliveryCounts] = Ref.of[IO, Map[String, Int]](Map.empty).map(DeliveryCounts(_))
}
