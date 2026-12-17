package dev.coilix.entity

import dev.coilix.common.id.Identifier
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * How a value of `A` is compared with a field. Instances exist for strings, numbers, `Boolean`, `Instant`, `LocalDate`,
 * identifiers and enums; a value type gives one with [[dev.coilix.entity.FieldValueOf.by]]:
 *
 * ```scala
 * given FieldValueOf[Vin] = FieldValueOf.by(_.value)
 * ```
 */
trait FieldValueOf[A] {

  /** The field value of `value`. */
  def apply(value: A): FieldValue
}

/** The instances of the standard types. */
object FieldValueOf {

  /** An instance from a function. */
  def instance[A](convert: A => FieldValue): FieldValueOf[A] =
    (value: A) => convert(value)

  /** An instance comparing `B`, for a type that is compared by a value of `B`. */
  def by[A, B](part: A => B)(using inner: FieldValueOf[B]): FieldValueOf[A] =
    instance(value => inner(part(value)))

  /** Strings as text. */
  given string: FieldValueOf[String] = instance(FieldValue.Text(_))

  /** Integers as whole numbers. */
  given int: FieldValueOf[Int] = instance(value => FieldValue.Whole(value.toLong))

  /** Long integers as whole numbers. */
  given long: FieldValueOf[Long] = instance(FieldValue.Whole(_))

  /** Doubles as decimals. */
  given double: FieldValueOf[Double] = instance(value => FieldValue.Decimal(BigDecimal(value)))

  /** Decimals as decimals. */
  given bigDecimal: FieldValueOf[BigDecimal] = instance(FieldValue.Decimal(_))

  /** Booleans as flags. */
  given boolean: FieldValueOf[Boolean] = instance(FieldValue.Flag(_))

  /** Instants as time. */
  given instant: FieldValueOf[Instant] = instance(FieldValue.Time(_))

  /** Dates as the start of the day in UTC. */
  given localDate: FieldValueOf[LocalDate] = instance(date => FieldValue.Time(date.atStartOfDay().toInstant(ZoneOffset.UTC)))

  /** Identifiers as their text. */
  given identifier[I <: Identifier]: FieldValueOf[I] = instance(id => FieldValue.Text(id.value))

  /** Enums as the names of their cases. */
  given enumCase[A <: scala.reflect.Enum]: FieldValueOf[A] = instance(value => FieldValue.Text(value.toString))
}
