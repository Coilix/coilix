package dev.coilix.web.circe

import dev.coilix.json.DecoderObject
import dev.coilix.json.EncoderObject
import dev.coilix.web.BodyReader
import dev.coilix.web.BodyWriter
import io.circe.Decoder
import io.circe.Encoder

/**
 * Reads a `@Body` of a type with a [[dev.coilix.json.DecoderObject]] or [[dev.coilix.json.JsonObject]] handle as JSON.
 *
 * Only types with a handle and lists of them are read as JSON, so a `String` body stays plain text. Import the givens of
 * this package next to the endpoints:
 *
 * ```scala
 * import dev.coilix.web.circe.given
 *
 * case class Booking(vin: Vin, slot: Instant) derives JsonObject
 *
 * @HttpApi("/bookings")
 * trait BookingApi derives HttpEndpoints {
 *   @Post("")
 *   def book(@Body booking: Booking): IO[Response[Booking]]
 * }
 * ```
 */
given jsonBodyReader[A](using decoder: DecoderObject[A]): BodyReader[A] = JsonBodyReader(decoder)

/** Reads a JSON array of a type with a handle that reads it. */
given jsonListReader[A](using decoder: DecoderObject[A]): BodyReader[List[A]] = JsonBodyReader(Decoder.decodeList(using decoder))

/** Writes a body of a type with an [[dev.coilix.json.EncoderObject]] or [[dev.coilix.json.JsonObject]] handle as JSON. */
given jsonBodyWriter[A](using encoder: EncoderObject[A]): BodyWriter[A] = JsonBodyWriter(encoder)

/** Writes a list of a type with a handle that writes it as a JSON array. */
given jsonListWriter[A](using encoder: EncoderObject[A]): BodyWriter[List[A]] = JsonBodyWriter(Encoder.encodeList(using encoder))
