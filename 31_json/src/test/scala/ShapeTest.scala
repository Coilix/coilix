package dev.coilix.json

import dev.coilix.common.shape.Shape
import dev.coilix.config.valuetype.Secret
import dev.coilix.json.fleet.Account
import dev.coilix.json.fleet.Charger
import dev.coilix.json.fleet.Vehicle
import dev.coilix.json.fleet.Vin
import io.circe.Decoder
import io.circe.Json
import io.circe.syntax.*
import munit.FunSuite

class ShapeTest extends FunSuite {

  private val vehicle = Vehicle(Vin("WVWZZZ1KZ6W000001"), 42L, "2026-01-05", 1200, Some("dent"), "wx 1234")

  private def text(value: String): Json = Json.fromString(value)

  test("removes, renames and adds fields and changes the value before writing") {
    assertEquals(
      vehicle.asJson.noSpaces,
      """{"vin":"WVWZZZ1KZ6W000001","since":"2026-01-05","plate":"WX 1234","kind":"car","vinLength":17}"""
    )
  }

  test("reads the renamed field, fills the removed ones and changes the value after reading") {
    val json = Json.obj(
      "vin"     -> text("WVWZZZ1KZ6W000001"),
      "since"   -> text("2026-01-05"),
      "plate"   -> text(" WX 1 "),
      "kind"    -> text("car"),
      "mileage" -> Json.fromInt(9)
    )
    assertEquals(json.as[Vehicle], Right(Vehicle(Vin("WVWZZZ1KZ6W000001"), -1L, "2026-01-05", 0, None, "WX 1")))
  }

  test("writes a type without its secret when the shape removes it") {
    assertEquals(Account("ann", Secret("hunter2")).asJson.noSpaces, """{"login":"ann"}""")
    assert(compileErrors("summon[Decoder[Account]]").contains("No given instance"))
  }

  test("rejects a selector that is not a constructor field") {
    val errors = compileErrors("JsonObject.shaped(Shape[fleet.Vehicle].removeField(_.vin.value))")
    assert(errors.contains("Choose a constructor field directly"), errors)
  }

  test("rejects a removed field that reading cannot fill") {
    val errors = compileErrors("JsonObject.shaped(Shape[fleet.Vehicle].removeField(_.plate))")
    assert(errors.contains("Vehicle.plate is removed from the JSON of a type that is also read"), errors)
    assertEquals(compileErrors("EncoderObject.shaped(Shape[fleet.Vehicle].removeField(_.plate))"), "")
  }

  test("rejects names written twice and a shape kept in a val") {
    val twice = compileErrors("""EncoderObject.shaped(Shape[fleet.Vehicle].renameField(_.plate, "vin"))""")
    assert(twice.contains("would write the field vin more than once"), twice)
    val kept  = compileErrors("val shape = Shape[fleet.Vehicle]; EncoderObject.shaped(shape)")
    assert(kept.contains("cannot be read at compile time"), kept)
  }

  test("rejects a shape on a sealed type") {
    val fields = compileErrors("""EncoderObject.shaped(Shape[fleet.Charger].beforeEncode(identity))""")
    assert(fields.contains("@Discriminator and @TypeName name the cases"), fields)
  }

  test("uses the given of a shaped type for the fields of other types") {
    assertEquals(Decoder[Option[Charger]].decodeJson(Json.obj("type" -> text("Portable"))), Right(Some(Charger.Portable)))
  }
}
