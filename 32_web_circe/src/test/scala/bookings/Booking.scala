package dev.coilix.web.circe
package bookings

import dev.coilix.json.JsonObject

case class Booking(driver: String, slot: Slot, service: Service) derives JsonObject
