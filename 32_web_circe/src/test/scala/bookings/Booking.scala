package dev.coilix.web.circe
package bookings

import dev.coilix.json.JsonObject

case class Booking(customer: String, slot: Slot, service: Service) derives JsonObject
