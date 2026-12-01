package com.example
package json

import dev.coilix.testkit.CoilixIOSuite
import dev.coilix.testkit.CoilixTestSetup
import dev.coilix.web.Status
import dev.coilix.web.WebServer
import dev.coilix.web.WebTestClient
import io.circe.jawn.decode
import io.circe.syntax.*
import munit.CatsEffectSuite

class ParcelTest extends CatsEffectSuite with CoilixIOSuite {
  private given CoilixTestSetup = CoilixTestSetup.forApplication[JsonApplication.type]

  private val parcel = Parcel(ParcelId("P-7"), ParcelSize.Small, Delivery.Courier("Main St 1"), None)

  test("a parcel goes to JSON and back") {
    val json = parcel.asJson.noSpaces
    assertEquals(json, """{"id":"P-7","size":"small","delivery":{"Courier":{"address":"Main St 1"}},"note":null}""")
    assertEquals(decode[Parcel](json), Right(parcel))
  }

  test("an alias of a case and a check of a value type apply when reading") {
    val big = """{"id":"P-8","size":"BIG","delivery":{"Pickup":{}},"note":null}"""
    assertEquals(decode[Parcel](big).map(_.size), Right(ParcelSize.Large))
    assert(decode[Parcel](big.replace("P-8", "8")).left.exists(_.getMessage.contains("starts with P-")))
  }

  coilixTest("the endpoints read and write JSON bodies") {
    bean[WebServer].application.map(WebTestClient(_)).flatMap { client =>
      for {
        listed  <- client.get("/parcels")
        cleared <- client.patch("/parcels/first", """{"note":{"value":null}}""")
        kept    <- client.patch("/parcels/first", "{}")
      } yield {
        assertEquals(listed.body, """[{"id":"P-1","size":"large","delivery":{"Pickup":{}},"note":"fragile"}]""")
        assertEquals((cleared.status, cleared.body.contains("\"note\":null")), (Status.Ok, true))
        assert(kept.body.contains("\"note\":\"fragile\""), kept.body)
      }
    }
  }
}
