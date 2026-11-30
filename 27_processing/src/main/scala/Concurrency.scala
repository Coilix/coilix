package dev.coilix.processing

import cats.effect.Deferred
import cats.effect.IO
import cats.effect.Ref
import cats.syntax.all.*
import fs2.Pipe
import fs2.Stream

/**
 * How many elements of one shard a [[dev.coilix.processing.StatelessProcessor]] processes at once.
 *
 * Whatever the concurrency, the elements are acknowledged in the order of the source, so an offset is committed only when
 * every element before it is done: an element that ends early waits for the ones before it.
 *
 * ```scala
 * override def concurrency: Concurrency[Payment] = Concurrency.perKey(8)(_.account.toString)
 * ```
 *
 * @tparam A
 *   the type of the elements
 */
enum Concurrency[-A] {

  /** One element at a time. */
  case Sequential extends Concurrency[Any]

  /** At most `limit` elements at a time, in any order. */
  case Parallel(limit: Int) extends Concurrency[Any]

  /** At most `limit` elements at a time, while elements with the same key are processed one after another, in their order. */
  case PerKey[A](limit: Int, key: A => String) extends Concurrency[A]

  /** The reason why this concurrency is invalid, if it is. */
  def problem: Option[String] =
    this match {
      case Sequential       => None
      case Parallel(limit)  => tooLow(limit)
      case PerKey(limit, _) => tooLow(limit)
    }

  /**
   * Runs `work` for every element of the stream with this concurrency and emits the results in the order of the elements.
   *
   * @param element
   *   the element of the processor in a value of the stream, for the key of `PerKey`
   */
  private[processing] def through[B, C](element: B => A)(work: B => IO[C]): Pipe[IO, B, C] =
    this match {
      case Sequential         => _.evalMap(work)
      case Parallel(limit)    => _.parEvalMap(limit)(work)
      case PerKey(limit, key) => keyed(limit, value => key(element(value)), work)
    }

  private def tooLow(limit: Int): Option[String] = Option.when(limit < 1)(s"has concurrency $limit, at least 1 is needed")

  private def keyed[B, C](limit: Int, key: B => String, work: B => IO[C]): Pipe[IO, B, C] =
    values =>
      Stream.eval(Ref.of[IO, Map[String, Deferred[IO, Unit]]](Map.empty)).flatMap { latest =>
        values.evalMap(queued(latest, key, _)).parEvalMap(limit)((value, before, done) =>
          inTurn(latest, key(value), before, done)(work(value))
        )
      }

  private def queued[B](
    latest: Ref[IO, Map[String, Deferred[IO, Unit]]],
    key:    B => String,
    value:  B
  ): IO[(B, Option[Deferred[IO, Unit]], Deferred[IO, Unit])] =
    Deferred[IO, Unit].flatMap(done =>
      latest.modify(current => (current.updated(key(value), done), current.get(key(value)))).map((value, _, done))
    )

  private def inTurn[C](
    latest: Ref[IO, Map[String, Deferred[IO, Unit]]],
    key:    String,
    before: Option[Deferred[IO, Unit]],
    done:   Deferred[IO, Unit]
  )(work: IO[C]): IO[C] =
    before.traverse_(_.get) *> work.guarantee(done.complete(()).void *> latest.update(forgotten(key, done)))

  private def forgotten(
    key:  String,
    done: Deferred[IO, Unit]
  )(current: Map[String, Deferred[IO, Unit]]): Map[String, Deferred[IO, Unit]] =
    if (current.get(key).contains(done)) current - key else current
}

/** The concurrencies of processors. */
object Concurrency {

  /** One element at a time. */
  def sequential: Concurrency[Any] = Sequential

  /** At most `limit` elements at a time, in any order. */
  def parallel(limit: Int): Concurrency[Any] = Parallel(limit)

  /** At most `limit` elements at a time, one after another for elements with the same `key`. */
  def perKey[A](limit: Int)(key: A => String): Concurrency[A] = PerKey(limit, key)
}
