package dev.coilix.common
package proto

import java.time.Instant
import java.util.UUID
import munit.FunSuite
import scala.concurrent.duration.DurationInt

final class ProtoCodecTest extends FunSuite {

  private final case class Test1(@ProtoNumber(1) a: Int) derives ProtoCodec

  private final case class Test2(@ProtoNumber(2) b: String) derives ProtoCodec

  private final case class Test4(@ProtoNumber(4) d: List[Int]) derives ProtoCodec

  private enum Priority derives ProtoCodec {
    @ProtoNumber(0) case Normal

    @ProtoNumber(1) case Urgent
  }

  private enum Command derives ProtoCodec {
    @ProtoNumber(1) case Pause

    @ProtoNumber(2) case Reshard(@ProtoNumber(1) shards: Int, @ProtoNumber(2) reason: Option[String])
  }

  private final case class Line(@ProtoNumber(1) sku: String, @ProtoNumber(2) quantity: Int) derives ProtoCodec

  private final case class Order(
    @ProtoNumber(1) id:       UUID,
    @ProtoNumber(2) at:       Instant,
    @ProtoNumber(3) lines:    List[Line],
    @ProtoNumber(4) priority: Priority,
    @ProtoNumber(5) note:     Option[String],
    @ProtoNumber(6) limits:   Map[String, Long],
    @ProtoNumber(7) command:  Command,
    @ProtoNumber(8) total:    BigDecimal,
    @ProtoNumber(9) delay:    scala.concurrent.duration.FiniteDuration,
    @ProtoNumber(10) urgent:  Boolean,
    @ProtoNumber(11) weight:  Double
  ) derives ProtoCodec

  private final case class Version1(@ProtoNumber(1) name: String) derives ProtoCodec

  private final case class Version2(@ProtoNumber(1) name: String, @ProtoNumber(2) tags: List[String]) derives ProtoCodec

  private final case class Holder(@ProtoNumber(1) line: Line) derives ProtoCodec

  private def hex(bytes: Array[Byte]): String = bytes.map(byte => f"${byte & 0xff}%02x").mkString(" ")

  private def roundTrip[A](value: A)(using codec: ProtoCodec[A]): Either[String, A] = codec.decode(codec.encode(value))

  test("writes the examples of the protobuf encoding guide byte for byte") {
    assertEquals(hex(ProtoCodec[Test1].encode(Test1(150))), "08 96 01")
    assertEquals(hex(ProtoCodec[Test2].encode(Test2("testing"))), "12 07 74 65 73 74 69 6e 67")
    assertEquals(hex(ProtoCodec[Test4].encode(Test4(List(3, 270, 86942)))), "22 06 03 8e 02 9e a7 05")
    assertEquals(hex(ProtoCodec[Test1].encode(Test1(-1))), "08 ff ff ff ff ff ff ff ff ff 01")
  }

  test("leaves out default values and reads them back") {
    assertEquals(ProtoCodec[Test1].encode(Test1(0)).length, 0)
    assertEquals(ProtoCodec[Test1].decode(Array.emptyByteArray), Right(Test1(0)))
  }

  test("reads a repeated number written unpacked, as older writers do") {
    val unpacked = ProtoWire.message(List(4 -> ProtoValue.Varint(3), 4 -> ProtoValue.Varint(270)))
    assertEquals(ProtoCodec[Test4].decode(ProtoWire.copyOf(unpacked)), Right(Test4(List(3, 270))))
  }

  test("writes and reads messages with every given type, nested messages, enums and oneof") {
    val order = Order(
      UUID.fromString("0b0c1f7e-2a6f-4a64-9d3b-6c2f1c8e5a10"),
      Instant.parse("2026-11-30T10:15:30.123456789Z"),
      List(Line("tea", 2), Line("coffee", 0)),
      Priority.Urgent,
      Some(""),
      Map("orders" -> 10L, "lines" -> 0L),
      Command.Reshard(4, Some("more partitions")),
      BigDecimal("12.50"),
      1500.millis,
      urgent = true,
      2.5
    )
    assertEquals(roundTrip(order), Right(order))
    assertEquals(roundTrip(order.copy(note = None, command = Command.Pause, priority = Priority.Normal)).map(_.note), Right(None))
  }

  test("writes simple values at the top level as field 1 of a message") {
    assertEquals(roundTrip(42), Right(42))
    assertEquals(roundTrip("zażółć"), Right("zażółć"))
    assertEquals(roundTrip(()), Right(()))
    assertEquals(roundTrip(List(Some(1), None).flatten), Right(List(1)))
  }

  test("skips fields it does not know and gives new fields their default, so versions understand each other") {
    val newer = ProtoCodec[Version2].encode(Version2("tea", List("green", "loose")))
    val older = ProtoCodec[Version1].encode(Version1("tea"))
    assertEquals(ProtoCodec[Version1].decode(newer), Right(Version1("tea")))
    assertEquals(ProtoCodec[Version2].decode(older), Right(Version2("tea", Nil)))
  }

  test("gives the path of a missing message and the reason of invalid bytes") {
    assertEquals(ProtoCodec[Holder].decode(Array.emptyByteArray), Left("Holder.line: missing"))
    assertEquals(ProtoCodec[Order].decode(Array[Byte](0x0a, 0x05)), Left("Bytes of length 5 at byte 1 go past the end"))
    assertEquals(ProtoCodec[Priority].decode(ProtoCodec[Int].encode(7)), Left("Priority has no value 7"))
  }

  test("maps a codec to another type and rejects values the mapping cannot read") {
    val shards = ProtoCodec[Int].imap(count => s"$count shards")(_.takeWhile(_.isDigit).toInt)
    assertEquals(shards.decode(shards.encode("12 shards")), Right("12 shards"))
    assert(ProtoCodec[UUID].decode(ProtoCodec[String].encode("not a uuid")).isLeft)
  }

  test("stops the compilation when a field has no number or two fields share one") {
    assert(
      compileErrors("final case class Bare(name: String) derives ProtoCodec").contains("name of Bare has no @ProtoNumber"),
      compileErrors("final case class Bare(name: String) derives ProtoCodec")
    )
    assert(
      compileErrors("final case class Twice(@ProtoNumber(1) a: Int, @ProtoNumber(1) b: Int) derives ProtoCodec")
        .contains("Twice repeats @ProtoNumber 1 (a, b)")
    )
    assert(
      compileErrors(
        "final case class Reserved(@ProtoNumber(19500) a: Int) derives ProtoCodec"
      ).contains("outside the numbers protobuf allows")
    )
  }

  test("renders a proto3 file with the messages and enums of the codecs") {
    val file = ProtoFile.render("shop", ProtoCodec[Order])
    assert(file.startsWith("syntax = \"proto3\";\n\npackage shop;\n\nimport \"google/protobuf/timestamp.proto\";"), file)
    assert(
      file.contains("message Order {\n  string id = 1;\n  google.protobuf.Timestamp at = 2;\n  repeated Line lines = 3;"),
      file
    )
    assert(file.contains("  optional string note = 5;\n  map<string, int64> limits = 6;"), file)
    assert(file.contains("enum Priority {\n  Normal = 0;\n  Urgent = 1;\n}"), file)
    assert(file.contains("message Command {\n  oneof value {\n    Pause Pause = 1;\n    Reshard Reshard = 2;\n  }\n}"), file)
  }
}
