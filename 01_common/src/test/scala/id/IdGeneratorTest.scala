package dev.coilix.common
package id

import cats.effect.IO
import cats.effect.testkit.TestControl
import cats.syntax.all.*
import java.time.Instant
import munit.CatsEffectSuite
import scala.concurrent.duration.DurationInt

final class IdGeneratorTest extends CatsEffectSuite {

  private case class LineKey(order: String, position: Int) derives CanonicalKey

  test("makes time-ordered identifiers of the type with the time of the clock") {
    TestControl.executeEmbed(IO.sleep(5.seconds) *> LineId.newId).map { id =>
      assertEquals(id.parts.map(parts => (parts.kind, parts.typeCode)), Some((IdKind.TimeOrdered, TypeCode(3))))
      assertEquals(id.createdAt, Some(Instant.ofEpochMilli(5000)))
    }
  }

  test("puts a time-ordered identifier in the given bucket") {
    LineId.newIdIn(Bucket(17)).map(id => assertEquals(id.bucket, Some(Bucket(17))))
  }

  test("makes different time-ordered identifiers in the same millisecond") {
    TestControl.executeEmbed(List.fill(100)(LineId.newId).sequence).map(ids => assertEquals(ids.distinct.size, 100))
  }

  test("makes the same deterministic identifier of equal keys, in the bucket of the key") {
    val id = LineId.ofKey(LineKey("o-1", 2))
    assertEquals(LineId.ofKey(LineKey("o-1", 2)), id)
    assertNotEquals(LineId.ofKey(LineKey("o-1", 3)), id)
    assertEquals(id.parts.map(parts => (parts.kind, parts.bucket)), Some((IdKind.Deterministic, Bucket.ofKey(LineKey("o-1", 2)))))
  }

  test("puts a deterministic identifier in the bucket of its parent") {
    LineId.deterministic(LineKey("o-1", 2), Some(Bucket(5))).generate.map(id => assertEquals(id.bucket, Some(Bucket(5))))
  }

  test("gives the identifier it was made with") {
    IdGenerator.Identity(LineId("known")).generate.map(id => assertEquals(id, LineId("known")))
  }

  test("reads only identifiers of its own type") {
    LineId.newId.map { id =>
      assertEquals(LineId.parse(id.value), Some(id))
      assertEquals(LineId.parse(LineId.ofKey(LineKey("o-1", 2)).value).isDefined, true)
      assertEquals(LineId.parse("not an id"), None)
    }
  }

  test("makes untyped identifiers of 22 characters without parts") {
    MessageId.newId.map(id => assertEquals((id.value.length, id.parts), (IdCodec.CoreLength, None)))
  }
}
