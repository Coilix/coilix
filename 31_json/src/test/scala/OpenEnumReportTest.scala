package dev.coilix.json

import cats.effect.IO
import dev.coilix.common.unrecognized.UnrecognizedValue
import dev.coilix.common.unrecognized.UnrecognizedValues
import dev.coilix.json.fleet.ServiceOrder
import java.util.concurrent.atomic.AtomicReference
import munit.CatsEffectSuite

class OpenEnumReportTest extends CatsEffectSuite {

  test("reports a name read into the other case of an open enum with its JSON path") {
    val reports = AtomicReference(List.empty[UnrecognizedValue])
    val kept    = (value: UnrecognizedValue) =>
      if (value.kind == "Service" && value.name == "glass-repair") { val _ = reports.updateAndGet(_ :+ value) }
    UnrecognizedValues.listening(kept).use { _ =>
      IO(io.circe.Json.fromFields(List("services" ->
        io.circe.Json.arr(io.circe.Json.fromString("oil-change"), io.circe.Json.fromString("glass-repair")))).as[ServiceOrder])
    } *> IO(assertEquals(reports.get, List(UnrecognizedValue("Service", "glass-repair", "the JSON path .services[1]"))))
  }
}
