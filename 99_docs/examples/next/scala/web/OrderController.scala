package com.example
package web

import cats.data.EitherT
import cats.effect.IO
import dev.coilix.annotation.Controller
import dev.coilix.common.EitherIO
import dev.coilix.web.Response

@Controller
final class OrderController extends OrderApi {
  private val orders = Map("o-1" -> "tea for anna", "o-2" -> "coffee for boris")

  override def list(customer: Option[String]): IO[String] =
    IO.pure(orders.values.filter(order => customer.forall(order.endsWith)).toList.sorted.mkString("\n"))

  override def find(id: String): EitherIO[OrderError, Response[String]] =
    EitherT.fromOption[IO](orders.get(id).map(Response.ok), OrderError.Unknown(id))

  override def place(item: String): IO[Response[String]] =
    IO.pure(Response.created(s"placed $item").withHeader("Location", "/orders/o-3"))
}
