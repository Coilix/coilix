package dev.coilix.cluster

import java.time.Instant
import java.util.UUID
import munit.FunSuite
import scala.concurrent.duration.DurationInt

final class ClusterCodecTest extends FunSuite {

  private enum Command derives ClusterCodec {
    case Pause

    case Reshard(shards: Int, reason: Option[String])
  }

  private final case class Request(id: UUID, at: Instant, commands: List[Command], limits: Map[String, Long]) derives ClusterCodec

  private def roundTrip[A](value: A)(using codec: ClusterCodec[A]): Either[String, A] = codec.decode(codec.encode(value))

  test("writes and reads the given types") {
    assertEquals(roundTrip(()), Right(()))
    assertEquals(roundTrip(true), Right(true))
    assertEquals(roundTrip(42), Right(42))
    assertEquals(roundTrip(Long.MaxValue), Right(Long.MaxValue))
    assertEquals(roundTrip(2.5), Right(2.5))
    assertEquals(roundTrip("zażółć"), Right("zażółć"))
    assertEquals(roundTrip(Instant.parse("2026-11-30T10:15:30.123456789Z")), Right(Instant.parse("2026-11-30T10:15:30.123456789Z")))
    assertEquals(roundTrip(1500.millis), Right(1500.millis))
    assertEquals(roundTrip(Option.empty[Int]), Right(None))
    assertEquals(roundTrip(List(Some("a"), None)), Right(List(Some("a"), None)))
    assertEquals(roundTrip(Map(1 -> "one", 2 -> "two")), Right(Map(1 -> "one", 2 -> "two")))
  }

  test("derives the codecs of case classes and enums") {
    val request = Request(
      UUID.fromString("0b0c1f7e-2a6f-4a64-9d3b-6c2f1c8e5a10"),
      Instant.EPOCH,
      List(Command.Pause, Command.Reshard(4, Some("more partitions")), Command.Reshard(2, None)),
      Map("orders" -> 10L)
    )
    assertEquals(roundTrip(request), Right(request))
  }

  test("maps a codec to another type") {
    val shards = ClusterCodec[Int].imap(count => s"$count shards")(_.takeWhile(_.isDigit).toInt)
    assertEquals(shards.decode(shards.encode("12 shards")), Right("12 shards"))
  }

  test("gives the reason when the bytes hold no value") {
    assert(ClusterCodec[String].decode(Array[Byte](0, 0)).isLeft)
    assertEquals(
      ClusterCodec[Command].decode(ClusterCodec[Int].encode(7)),
      Left("IllegalArgumentException: No case with ordinal 7")
    )
  }
}
