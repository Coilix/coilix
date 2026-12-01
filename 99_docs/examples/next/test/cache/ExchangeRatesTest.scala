package com.example
package cache

import cats.effect.IO
import cats.effect.Ref
import cats.effect.testkit.TestControl
import cats.syntax.all.*
import dev.coilix.cache.CacheSettings
import dev.coilix.cache.Caches
import dev.coilix.cache.CachesSettings
import munit.CatsEffectSuite
import scala.concurrent.duration.DurationInt

class ExchangeRatesTest extends CatsEffectSuite {
  private val caches = Caches.default(CachesSettings(Map("rates" -> CacheSettings(timeToLive = Some(10.minutes)))))

  private def countingBank(calls: Ref[IO, Int]): Bank =
    currency => calls.update(_ + 1).as(BigDecimal(4.3))

  test("asks the bank once for concurrent requests and again after the time to live") {
    TestControl.executeEmbed(Ref.of[IO, Int](0).flatMap { calls =>
      caches.resource[String, BigDecimal]("rates").use { rates =>
        val exchange = ExchangeRates(rates, countingBank(calls))
        for {
          _      <- List.fill(5)(exchange.rate("EUR")).parSequence
          before <- calls.get
          _      <- IO.sleep(11.minutes)
          _      <- exchange.rate("EUR")
          after  <- calls.get
        } yield assertEquals((before, after), (1, 2))
      }
    })
  }
}
