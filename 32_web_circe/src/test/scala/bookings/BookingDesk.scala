package dev.coilix.web.circe
package bookings

import cats.effect.IO
import dev.coilix.annotation.Controller
import dev.coilix.web.Response

@Controller
final class BookingDesk extends BookingApi {
  override def list(): IO[List[Booking]] = IO.pure(List(Booking("Ann", Slot(8), Service.Tyres)))

  override def book(booking: Booking): IO[Response[Booking]] = IO.pure(Response.created(booking))

  override def bookAll(bookings: List[Booking]): IO[String] = IO.pure(s"booked ${bookings.size}")

  override def note(text: String): IO[String] = IO.pure(s"noted: $text")
}
