package com.example
package json

import dev.coilix.annotation.Discriminator
import dev.coilix.json.JsonObject

sealed trait ParcelEvent derives JsonObject {
  @Discriminator def kind: ParcelEventKind
}

object ParcelEvent {
  final case class Scanned(depot: String) extends ParcelEvent {
    val kind: ParcelEventKind.Scanned.type = ParcelEventKind.Scanned
  }

  case object Delivered extends ParcelEvent {
    val kind: ParcelEventKind.Delivered.type = ParcelEventKind.Delivered
  }
}
