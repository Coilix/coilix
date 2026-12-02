package dev.coilix.json

import dev.coilix.common.edit.EditOption
import dev.coilix.config.valuetype.Secret
import dev.coilix.json.fleet.Car
import dev.coilix.json.fleet.Colour
import dev.coilix.json.fleet.Drive
import dev.coilix.json.fleet.Drive.Battery
import dev.coilix.json.fleet.Drive.Combustion
import dev.coilix.json.fleet.Drive.Towed
import dev.coilix.json.fleet.Engine
import dev.coilix.json.fleet.Fuel
import dev.coilix.json.fleet.Owner
import dev.coilix.json.fleet.Part
import dev.coilix.json.fleet.Receipt
import dev.coilix.json.fleet.Service
import dev.coilix.json.fleet.ServiceOrder
import dev.coilix.json.fleet.SignIn
import dev.coilix.json.fleet.Vin
import dev.coilix.json.fleet.Workshop
import io.circe.Decoder
import io.circe.DecodingFailure
import io.circe.Encoder
import io.circe.Json
import io.circe.syntax.*
import munit.FunSuite

class JsonObjectTest extends FunSuite {

  private val vin = Vin("WVWZZZ1KZ6W000001")

  private val car = Car(
    vin,
    Fuel.Electric,
    Colour.Silver,
    Some(Owner("Ann", None)),
    List("company"),
    Map("2026" -> 12000),
    EditOption.SetTo(None)
  )

  private val carJson = Json.obj(
    "vin"     -> Json.fromString("WVWZZZ1KZ6W000001"),
    "fuel"    -> Json.fromString("electric"),
    "colour"  -> Json.fromString("Silver"),
    "owner"   -> Json.obj("name" -> Json.fromString("Ann"), "phone" -> Json.Null),
    "tags"    -> Json.arr(Json.fromString("company")),
    "mileage" -> Json.obj("2026" -> Json.fromInt(12000)),
    "note"    -> Json.obj("value" -> Json.Null)
  )

  test("writes value types as their value, enums by name and nested handles as objects") {
    assertEquals(car.asJson, carJson)
  }

  test("reads what it writes") {
    assertEquals(carJson.as[Car], Right(car))
  }

  test("reads enum cases by alias and regardless of letter case when the enum allows it") {
    assertEquals(fuelOf("ev"), Right(Fuel.Electric))
    assertEquals(fuelOf("DIESEL"), Right(Fuel.Diesel))
    assert(fuelOf("coal").left.exists(_.message.contains("expected one of: Petrol, Diesel, electric")), fuelOf("coal"))
  }

  test("reads a name no case of an open enum has into its @EnumOther case and writes it back unchanged") {
    val order = ServiceOrder(List(Service.OilChange, Service.Other("tyre-swap")))
    val json  = Json.obj("services" -> Json.arr(Json.fromString("oil-change"), Json.fromString("tyre-swap")))
    assertEquals((order.asJson, json.as[ServiceOrder]), (json, Right(order)))
  }

  test("reads the three states of an edit, and a missing edit as no edit") {
    assertEquals(noteOf(Some(Json.Null)), Right(EditOption.NoEdit))
    assertEquals(noteOf(None), Right(EditOption.NoEdit))
    assertEquals(noteOf(Some(Json.obj("value" -> Json.Null))), Right(EditOption.SetTo(None)))
    assertEquals(noteOf(Some(Json.obj("value" -> Json.fromString("Wash")))), Right(EditOption.SetTo(Some("Wash"))))
    assert(noteOf(Some(Json.obj())).isLeft)
  }

  test("writes no edit as null") {
    assertEquals(car.copy(note = EditOption.NoEdit).asJson.hcursor.downField("note").focus, Some(Json.Null))
  }

  test("reads a missing optional field as None and fails on a missing required field with its path") {
    assertEquals(Json.obj("name" -> Json.fromString("Bob")).as[Owner], Right(Owner("Bob", None)))
    val failure = carJson.mapObject(_.remove("tags")).as[Car]
    assertEquals(failure.left.map(_.pathToRootString), Left(Some(".tags")))
  }

  test("reads a missing field with a default value as its default, and a present one from the JSON") {
    assertEquals(Json.obj("name" -> Json.fromString("North")).as[Workshop], Right(Workshop("North")))
    assertEquals(
      Json.obj("name" -> Json.fromString("North"), "bays" -> Json.fromInt(4), "phone" -> Json.Null).as[Workshop],
      Right(Workshop("North", 4, Nil, None))
    )
    assertEquals(Json.obj("bays" -> Json.fromInt(4)).as[Workshop].left.map(_.pathToRootString), Left(Some(".name")))
  }

  test("rejects a value type that its constructor rejects, with the message of the check") {
    val failure = carJson.mapObject(_.add("vin", Json.fromString("short"))).as[Car]
    assertEquals(failure.left.map(_.message), Left("VIN must have 17 characters, but is short"))
    assertEquals(failure.left.map(_.pathToRootString), Left(Some(".vin")))
  }

  test("writes the cases of a sealed trait as an object named after the case") {
    val drives: List[Drive] = List(Combustion(1.6), Battery(420, Some(true)), Towed)
    assertEquals(
      drives.asJson,
      Json.arr(
        Json.obj("Combustion" -> Json.obj("litres" -> Json.fromDoubleOrNull(1.6))),
        Json.obj("Battery"    -> Json.obj("range" -> Json.fromInt(420), "fast" -> Json.True)),
        Json.obj("Towed"      -> Json.obj())
      )
    )
    assertEquals(drives.asJson.as[List[Drive]], Right(drives))
  }

  test("fails on an object that names no case of the sealed trait") {
    val failure = Json.obj("Sail" -> Json.obj()).as[Drive]
    assert(failure.left.exists(_.message.contains("one field named after its case: Combustion, Battery, Towed")), failure)
  }

  test("writes an enum with parameters like a sealed trait") {
    val engines: List[Engine] = List(Engine.Hybrid(50), Engine.Manual)
    assertEquals(
      engines.asJson,
      Json.arr(Json.obj("Hybrid" -> Json.obj("range" -> Json.fromInt(50))), Json.obj("Manual" -> Json.obj()))
    )
    assertEquals(engines.asJson.as[List[Engine]], Right(engines))
  }

  test("writes and reads a recursive type") {
    val part = Part("brake", List(Part("pad", Nil), Part("disc", Nil)))
    assertEquals(part.asJson.as[Part], Right(part))
  }

  test("gives an encoder-only handle no decoder") {
    assertEquals(Receipt(vin, BigDecimal(120)).asJson.noSpaces, """{"vin":"WVWZZZ1KZ6W000001","total":120}""")
    assert(compileErrors("summon[Decoder[Receipt]]").contains("No given instance"))
  }

  test("reads a secret but refuses to write it") {
    val signIn = Json.obj("login" -> Json.fromString("ann"), "password" -> Json.fromString("s3cret")).as[SignIn]
    assertEquals(signIn.map(_.password.value), Right("s3cret"))
    assert(compileErrors("summon[Encoder[SignIn]]").contains("No given instance"))
    assert(
      compileErrors("JsonObject.derived[SignIn]").contains("SignIn.password is a Secret, which is never written as JSON"),
      compileErrors("JsonObject.derived[SignIn]")
    )
  }

  test("names the field and the handle to add when a field type has no codec") {
    val errors = compileErrors("case class Shop(garage: dev.coilix.json.fleet.Garage) derives JsonObject")
    assert(errors.contains("Shop.garage of type dev.coilix.json.fleet.Garage has no circe Encoder"), errors)
    assert(errors.contains("derives EncoderObject or derives JsonObject"), errors)
  }

  test("rejects a type that is neither a case class, a sealed type, an enum nor a value type") {
    assert(compileErrors("JsonObject.derived[Secret]").contains("never written"))
    assert(compileErrors("DecoderObject.derived[String]").contains("cannot derive a JSON handle"))
  }

  private def fuelOf(name: String): Either[DecodingFailure, Fuel] =
    carJson.mapObject(_.add("fuel", Json.fromString(name))).as[Car].map(_.fuel)

  private def noteOf(note: Option[Json]): Either[DecodingFailure, EditOption[String]] =
    carJson.mapObject(json => note.fold(json.remove("note"))(json.add("note", _))).as[Car].map(_.note)
}
