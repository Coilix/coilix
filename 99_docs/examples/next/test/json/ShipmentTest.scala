package com.example
package json

import io.circe.jawn.decode
import io.circe.syntax.*
import munit.FunSuite

class ShipmentTest extends FunSuite {

  test("a shipment is written in its shape and read back") {
    val shipment = Shipment(ParcelId("P-9"), 14, "2026-12-03", 2500, Some("Post"))
    val json     = shipment.asJson.noSpaces
    assertEquals(json, """{"id":"P-9","sent":"2026-12-03","weightGrams":2500,"carrier":"Post","weightKg":2.5}""")
    assertEquals(decode[Shipment](json.replace("\"Post\"", "\" Post \"")), Right(shipment.copy(warehouseRow = 0)))
  }

  test("a notification names its case in the field type") {
    val notifications: List[Notification] = List(Notification.Email("ann@example.com"), Notification.Silent)
    val json = notifications.asJson.noSpaces
    assertEquals(json, """[{"type":"email","address":"ann@example.com"},{"type":"Silent"}]""")
    assertEquals(decode[List[Notification]](json), Right(notifications))
    assertEquals(decode[Notification]("""{"type":"text","phone":"123"}"""), Right(Notification.Sms("123")))
  }

  test("a parcel event is told apart by the value of its kind") {
    val events: List[ParcelEvent] = List(ParcelEvent.Scanned("Warsaw"), ParcelEvent.Delivered)
    val json = events.asJson.noSpaces
    assertEquals(json, """[{"kind":"scanned","depot":"Warsaw"},{"kind":"delivered"}]""")
    assertEquals(decode[List[ParcelEvent]](json), Right(events))
  }
}
