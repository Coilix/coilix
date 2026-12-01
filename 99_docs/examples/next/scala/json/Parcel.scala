package com.example
package json

import dev.coilix.json.JsonObject

final case class Parcel(id: ParcelId, size: ParcelSize, delivery: Delivery, note: Option[String]) derives JsonObject
