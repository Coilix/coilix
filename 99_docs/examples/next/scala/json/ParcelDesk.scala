package com.example
package json

import cats.effect.IO
import dev.coilix.annotation.Controller

@Controller
final class ParcelDesk extends ParcelApi {
  private val parcel = Parcel(ParcelId("P-1"), ParcelSize.Large, Delivery.Pickup, Some("fragile"))

  override def list(): IO[List[Parcel]] = IO.pure(List(parcel))

  override def change(change: ParcelChange): IO[Parcel] =
    IO.pure(parcel.copy(note = change.note.applyTo(parcel.note)))
}
