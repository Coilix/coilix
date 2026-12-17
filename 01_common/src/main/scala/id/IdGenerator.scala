package dev.coilix.common
package id

import cats.effect.IO

/**
 * Makes identifiers of the type `I`, so code that creates an object can be given the way its identifier is made: a new
 * time-ordered one, the one of a key, or one already known.
 *
 * ```scala
 * def create(order: OrderDraft, ids: IdGenerator[OrderId]): IO[Order] =
 *   ids.generate.map(id => Order(id, order.lines))
 *
 * create(draft, OrderId.timeOrdered())
 * create(draft, OrderId.deterministic(OrderKey(shop, 7)))
 * create(draft, IdGenerator.Identity(knownId))
 * ```
 *
 * Time-ordered identifiers take the time from `IO.realTime`, so tests can control it, and random bits from a shared
 * `java.security.SecureRandom`.
 *
 * @tparam I
 *   the identifier
 */
trait IdGenerator[I] {

  /** The identifier. */
  def generate: IO[I]
}

/** The ways of making identifiers. */
object IdGenerator {

  /** New time-ordered identifiers of `idType` in `bucket`, or in a random bucket. */
  case class TimeOrdered[I <: Identifier](idType: IdType[I], bucket: Option[Bucket]) extends IdGenerator[I] {

    override def generate: IO[I] =
      for {
        millis <- IO.realTime.map(_.toMillis)
        bytes  <- IdRandom.bytes(13)
      } yield idType(IdCodec.timeOrdered(idType.typeCode, bucket.getOrElse(Bucket.of(bytes(11), bytes(12))), millis, bytes))
  }

  /** The identifier of `key`, in `bucket` or in the bucket of the key, the same in every process. */
  case class Deterministic[I <: Identifier, K](idType: IdType[I], key: K, bucket: Option[Bucket])(using
    canonical: CanonicalKey[K]
  ) extends IdGenerator[I] {

    /** The identifier, known without an effect. */
    def id: I =
      idType(IdCodec.deterministic(idType.typeCode, bucket.getOrElse(Bucket.ofKey(key)), canonical.bytes(key)))

    override def generate: IO[I] = IO.pure(id)
  }

  /** New identifiers of `idType` without a type. */
  case class Untyped[I <: Identifier](idType: UntypedIdType[I]) extends IdGenerator[I] {

    override def generate: IO[I] =
      for {
        millis <- IO.realTime.map(_.toMillis)
        bytes  <- IdRandom.bytes(11)
      } yield idType(IdCodec.core(millis, bytes))
  }

  /** The identifier `id`, already known, such as one given by the caller. */
  case class Identity[I](id: I) extends IdGenerator[I] {

    override def generate: IO[I] = IO.pure(id)
  }
}
