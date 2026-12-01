package dev.coilix.json

import dev.coilix.json.fleet.Colour
import io.circe.Decoder
import io.circe.Encoder
import io.circe.Json
import munit.FunSuite

class JsonCodecsTest extends FunSuite {

  private val colours = JsonCodecs.plainEnum[Colour](List("red" -> Colour.Red, "silver" -> Colour.Silver))

  test("writes and reads enum cases by the names it is given") {
    assertEquals(JsonCodecs.enumEncoder[Colour](colours)(Colour.Red), Json.fromString("red"))
    assertEquals(JsonCodecs.enumDecoder[Colour](colours).decodeJson(Json.fromString("silver")), Right(Colour.Silver))
  }

  test("fails a value type with the class of a failure without a message") {
    val decoder = JsonCodecs.valueDecoder[Int, Int](Decoder.decodeInt, _ => throw IllegalStateException())
    assertEquals(decoder.decodeJson(Json.fromInt(1)).left.map(_.message), Left("IllegalStateException"))
  }

  test("reads a case class only from an object") {
    val decoder = JsonCodecs.recordDecoder[String](_ => Right("read"))
    assertEquals(decoder.decodeJson(Json.obj()), Right("read"))
    assertEquals(decoder.decodeJson(Json.arr()).left.map(_.message), Left("Expected an object, but got array"))
  }

  test("reads a case of a sealed type only from an object with one field") {
    val decoder = JsonCodecs.choiceDecoder[Int]("Size", List("Small" -> Decoder.const(1), "Large" -> Decoder.const(2)))
    assertEquals(decoder.decodeJson(Json.obj("Large" -> Json.obj())), Right(2))
    assertEquals(
      decoder.decodeJson(Json.obj("Small" -> Json.obj(), "Large" -> Json.obj())).left.map(_.message),
      Left("Size must be an object with one field named after its case: Small, Large")
    )
  }

  test("writes a value of a sealed type that no case matches as null") {
    assertEquals(JsonCodecs.choiceEncoder[Int](List(_ => None))(1), Json.Null)
  }

  test("creates handles lazily from codecs") {
    val handle = JsonObject.instance[Int](Encoder.encodeInt, Decoder.decodeInt)
    assertEquals(handle(3), Json.fromInt(3))
    assertEquals(handle.decodeJson(Json.fromInt(4)), Right(4))
    assertEquals(EncoderObject.instance[Int](Encoder.encodeInt)(5), Json.fromInt(5))
    assertEquals(DecoderObject.instance[Int](Decoder.decodeInt).decodeJson(Json.fromInt(6)), Right(6))
  }
}
