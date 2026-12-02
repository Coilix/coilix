package com.example
package web

import cats.effect.IO
import dev.coilix.common.EitherIO
import dev.coilix.security.Public
import dev.coilix.web.Body
import dev.coilix.web.Get
import dev.coilix.web.HttpApi
import dev.coilix.web.HttpEndpoints
import dev.coilix.web.Path
import dev.coilix.web.Post
import dev.coilix.web.Query
import dev.coilix.web.Response

@HttpApi("/orders")
@Public
trait OrderApi derives HttpEndpoints {
  @Get("")
  def list(@Query customer: Option[String]): IO[String]

  @Get("/{id}")
  def find(@Path id: String): EitherIO[OrderError, Response[String]]

  @Post("")
  def place(@Body item: String): IO[Response[String]]
}
