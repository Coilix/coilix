package dev.coilix.json

import dev.coilix.json.fleet.Charger
import dev.coilix.json.fleet.Payment
import dev.coilix.json.fleet.Route
import dev.coilix.json.fleet.Signal
import io.circe.Json
import io.circe.syntax.*
import munit.FunSuite

class DiscriminatorTest extends FunSuite {

  private def text(value: String): Json = Json.fromString(value)

  test("names the case in the field that @Discriminator on the trait gives") {
    val chargers: List[Charger] = List(Charger.Wallbox(11), Charger.Station("Depot", List("CCS")), Charger.Portable)
    val written = chargers.asJson
    assertEquals(
      written.noSpaces,
      """[{"type":"Wallbox","kilowatts":11},{"type":"Station","name":"Depot","plugs":["CCS"]},{"type":"Portable"}]"""
    )
    assertEquals(written.as[List[Charger]], Right(chargers))
    val unknown = Json.obj("type" -> text("Pylon")).as[Charger]
    assert(unknown.left.exists(_.getMessage.contains("Wallbox, Station, Portable")), unknown.toString)
  }

  test("writes a case by its @TypeName and reads its aliases") {
    val routes: List[Route] = List(Route.Road(12), Route.Air)
    assertEquals(routes.asJson.noSpaces, """[{"road":{"kilometres":12}},{"air":{}}]""")
    assertEquals(Json.obj("plane" -> Json.obj()).as[Route], Right(Route.Air))
  }

  test("writes the enum value of a typed discriminator by the names of the enum") {
    val payments: List[Payment] = List(Payment.Card("4242"), Payment.Cash)
    val written = payments.asJson
    assertEquals(written.noSpaces, """[{"kind":"card","lastDigits":"4242"},{"kind":"cash"}]""")
    assertEquals(written.as[List[Payment]], Right(payments))
    assertEquals(Json.obj("kind" -> text("debit"), "lastDigits" -> text("1")).as[Payment], Right(Payment.Card("1")))
    assertEquals(payments.map(_.kind.toString), List("Card", "Cash"))
  }

  test("tells an enum value without a case apart from a name the enum does not have") {
    val voucher = Json.obj("kind" -> text("voucher")).as[Payment]
    assert(voucher.left.exists(_.getMessage.contains("naming its case: Card, Cash")), voucher.toString)
    assert(Json.obj("kind" -> text("cheque")).as[Payment].isLeft)
  }

  test("writes the text of a typed discriminator under the field the annotation names") {
    val signals: List[Signal] = List(Signal.Opened(2), Signal.Locked)
    val written = signals.asJson
    assertEquals(written.noSpaces, """[{"event":"door-opened","door":2},{"event":"locked"}]""")
    assertEquals(written.as[List[Signal]], Right(signals))
  }

  test("rejects a discriminator without a field name, of another type or marked twice") {
    val unnamed = compileErrors(
      """@dev.coilix.annotation.Discriminator sealed trait Door derives JsonObject; case object Front extends Door"""
    )
    assert(unnamed.contains("must name the field"), unnamed)
    val number  = compileErrors(
      """sealed trait Door derives JsonObject { @dev.coilix.annotation.Discriminator def code: Int }; case object Front extends Door { final val code = 1 }"""
    )
    assert(number.contains("must be a String or an enum without parameters"), number)
    val twice   = compileErrors(
      """@dev.coilix.annotation.Discriminator("type") sealed trait Door derives JsonObject {   @dev.coilix.annotation.Discriminator def code: String }; case object Front extends Door { final val code = "front" }"""
    )
    assert(twice.contains("marks its discriminator twice"), twice)
  }

  test("rejects a case whose value the compiler does not see in its type") {
    val widened = compileErrors(
      """sealed trait Fee derives JsonObject { @dev.coilix.annotation.Discriminator def kind: fleet.PaymentKind }; case object Cashless extends Fee { val kind = fleet.PaymentKind.Card }"""
    )
    assert(widened.contains("val kind: PaymentKind.Cashless.type = PaymentKind.Cashless"), widened)
    val text    = compileErrors(
      """sealed trait Fee derives JsonObject { @dev.coilix.annotation.Discriminator def kind: String }; case object Cashless extends Fee { val kind: String = "cashless" }"""
    )
    assert(text.contains("final val kind = \"cashless\""), text)
  }

  test("rejects repeated names, @TypeName next to a typed discriminator and a field named like the discriminator") {
    val repeated = compileErrors(
      """sealed trait Door derives JsonObject; @dev.coilix.annotation.TypeName("door") case object Front extends Door; @dev.coilix.annotation.TypeName(value = "back", aliases = Array("door")) case object Back extends Door"""
    )
    assert(repeated.contains("is named door"), repeated)
    val named    = compileErrors(
      """sealed trait Door derives JsonObject { @dev.coilix.annotation.Discriminator def code: String }; @dev.coilix.annotation.TypeName("front") case object Front extends Door { final val code = "front" }"""
    )
    assert(named.contains("has @TypeName"), named)
    val clash    = compileErrors(
      """@dev.coilix.annotation.Discriminator("name") sealed trait Door derives JsonObject; case class Side(name: String) extends Door"""
    )
    assert(clash.contains("has a field name, which is also the discriminator"), clash)
  }
}
