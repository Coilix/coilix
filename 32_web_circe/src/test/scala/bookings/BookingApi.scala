package dev.coilix.web.circe
package bookings

import cats.effect.IO
import dev.coilix.security.Public
import dev.coilix.web.Body
import dev.coilix.web.Get
import dev.coilix.web.HttpApi
import dev.coilix.web.HttpEndpoints
import dev.coilix.web.Post
import dev.coilix.web.Response
import dev.coilix.web.circe.given

@HttpApi("/bookings")
@Public
trait BookingApi derives HttpEndpoints {
  @Get("")
  def list(): IO[List[Booking]]

  @Post("")
  def book(@Body booking: Booking): IO[Response[Booking]]

  @Post("/batch")
  def bookAll(@Body bookings: List[Booking]): IO[String]

  @Post("/notes")
  def note(@Body text: String): IO[String]
}
