package dev.coilix.config
package enums

import cats.effect.IO
import dev.coilix.common.unrecognized.UnrecognizedValue
import dev.coilix.common.unrecognized.UnrecognizedValues
import dev.coilix.config.ConfigError.orThrow
import dev.coilix.config.enums.OpenEnums.reportIfOther
import java.util.concurrent.atomic.AtomicReference
import munit.CatsEffectSuite

class OpenEnumReportsTest extends CatsEffectSuite {

  private def heard(at: String)(body: => Unit): IO[List[UnrecognizedValue]] = {
    val reports = AtomicReference(List.empty[UnrecognizedValue])
    val kept    = (value: UnrecognizedValue) => if (value.location.contains(at)) { val _ = reports.updateAndGet(_ :+ value) }
    UnrecognizedValues.listening(kept).use(_ => IO(body)) *> IO(reports.get)
  }

  test("reports a name of the configuration read into the other case, with its key") {
    heard("'alerts.") {
      val _ = ConfigBinder.default.bind(
        ConfigTrees.parse("alerts { channel = pigeon, backup = sms }"),
        "alerts.channel",
        classOf[Channel]
      ).orThrow
      val _ = ConfigBinder.default.bind(
        ConfigTrees.parse("alerts { channel = pigeon, backup = sms }"),
        "alerts.backup",
        classOf[Channel]
      ).orThrow
    }.assertEquals(List(UnrecognizedValue("Channel", "pigeon", "the configuration key 'alerts.channel'")))
  }

  test("reportIfOther reports the other case with the place of the call and keeps known cases quiet") {
    heard("OpenEnumReportsTest.scala:") {
      val _ = Channel.Sms.reportIfOther
      val _ = (Channel.Other("fax"): Channel).reportIfOther
    }.map(_.map(value => (value.kind, value.name))).assertEquals(List(("Channel", "fax")))
  }
}
