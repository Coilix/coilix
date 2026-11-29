package com.example
package catseffect

import cats.effect.ExitCode
import cats.effect.unsafe.IORuntime
import dev.coilix.boot.CoilixIOStartup
import dev.coilix.concurrency.TaskExecutor
import dev.coilix.testkit.CoilixContextOps
import dev.coilix.testkit.CoilixTestSetup
import scala.concurrent.Await
import scala.concurrent.duration.DurationInt

final class CatsEffectTest extends munit.FunSuite with CoilixContextOps {
  private val setup = CoilixTestSetup.forApplication[CatsEffectApplication.type]

  test("tasks of Coilix run on the compute pool of cats-effect") {
    setup.use {
      assert(Await.result(bean[TaskExecutor].submit(Thread.currentThread.getName), 5.seconds).startsWith("io-compute-"))
    }
  }

  test("beans receive the values of Resource and IO beans, and the resource closes with the application") {
    val (pool, report) = setup.use((bean[ConnectionPool], bean[MigrationReport]))
    assertEquals((report.applied, pool.isOpen), (3, false))
  }

  test("IO lifecycle methods fill the cache at startup and clear it when the application closes") {
    val (cache, size) = setup.use((bean[ProductCache], bean[ProductCache].size))
    assertEquals((size, cache.size), (2, 0))
  }

  test("a ServiceLifecycle bean starts with the application and stops when it closes") {
    val (rates, polish) = setup.use((bean[ShippingRates], bean[ShippingRates].rateTo("PL")))
    assertEquals((polish, rates.rateTo("PL")), (Some(BigDecimal(15)), None))
  }

  test("an IO runner runs with the other runners") {
    assertEquals(setup.withRunners.use(bean[PriceCheck].checkedProducts), 2)
  }

  test("the application starts as an IOApp and ends after its runners with exit-after-runners") {
    val runtime = IORuntime.builder().build()
    try {
      val exitCode = CoilixIOStartup
        .run[CatsEffectApplication.type](List("--coilix.cats-effect.exit-after-runners=true"), runtime)
        .unsafeRunSync()(using runtime)
      assertEquals(exitCode, ExitCode.Success)
    } finally {
      runtime.shutdown()
    }
  }
}
