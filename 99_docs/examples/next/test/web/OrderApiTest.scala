package com.example
package web

import dev.coilix.testkit.CoilixIOSuite
import dev.coilix.testkit.CoilixTestSetup
import dev.coilix.web.Status
import dev.coilix.web.WebServer
import dev.coilix.web.WebTestClient
import munit.CatsEffectSuite

class OrderApiTest extends CatsEffectSuite with CoilixIOSuite {
  private given CoilixTestSetup = CoilixTestSetup.forApplication[WebApplication.type]

  coilixTest("lists the orders that a user placed and finds one by its id") {
    bean[WebServer].application.map(WebTestClient(_)).flatMap { client =>
      for {
        listed <- client.get("/orders?placedBy=anna")
        found  <- client.get("/orders/o-2")
      } yield {
        assertEquals((listed.status, listed.body), (Status.Ok, "tea for anna"))
        assertEquals((found.status, found.body), (Status.Ok, "coffee for boris"))
      }
    }
  }

  coilixTest("answers an unknown order with 404 in the format of Problem Details") {
    bean[WebServer].application.map(WebTestClient(_)).flatMap(_.get("/orders/o-9")).map { response =>
      assertEquals(response.status, Status.NotFound)
      assertEquals(response.header("content-type"), Some("application/problem+json"))
      assert(response.body.contains("\"code\":\"order.unknown\""), response.body)
    }
  }

  coilixTest("places an order and answers 201 with its location") {
    bean[WebServer].application.map(WebTestClient(_)).flatMap(_.post("/orders", "cake")).map { response =>
      assertEquals(
        (response.status, response.body, response.header("location")),
        (Status.Created, "placed cake", Some("/orders/o-3"))
      )
    }
  }
}
