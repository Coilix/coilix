package com.example
package json

import cats.effect.IO
import dev.coilix.security.Public
import dev.coilix.web.Body
import dev.coilix.web.Get
import dev.coilix.web.HttpApi
import dev.coilix.web.HttpEndpoints
import dev.coilix.web.Patch
import dev.coilix.web.circe.given

@HttpApi("/parcels")
@Public
trait ParcelApi derives HttpEndpoints {
  @Get("")
  def list(): IO[List[Parcel]]

  @Patch("/first")
  def change(@Body change: ParcelChange): IO[Parcel]
}
