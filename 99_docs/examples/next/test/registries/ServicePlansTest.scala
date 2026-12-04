package com.example
package registries

import cats.effect.IO
import dev.coilix.testkit.CoilixIOSuite
import dev.coilix.testkit.CoilixTestSetup
import munit.CatsEffectSuite

final class ServicePlansTest extends CatsEffectSuite with CoilixIOSuite {

  test("names the plans by their classes or by the annotation") {
    assertEquals(ServicePlans.keys, List("air-conditioning", "brakes", "oil-change"))
    assertEquals(ServicePlans.totalHours(List("oil-change", "brakes")), 4)
  }

  coilixTest("leaves out the air conditioning in winter", winter) {
    IO(assertEquals(ServicePlans.keys, List("brakes", "oil-change")))
  }

  private def winter: CoilixTestSetup = CoilixTestSetup.forPackages("com.example.registries").withProfiles("winter")
}
