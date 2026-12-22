package dev.coilix.common
package id

import cats.effect.IO
import cats.effect.testkit.TestControl
import cats.syntax.all.*
import java.time.Instant
import munit.CatsEffectSuite
import scala.concurrent.duration.DurationInt

final class IdGeneratorTest extends CatsEffectSuite {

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
    val id = PositionId.ofKey(PositionId.Line("o-1", 2))
    assertEquals(PositionId.ofKey(PositionId.Line("o-1", 2)), id)
    assertNotEquals(PositionId.ofKey(PositionId.Line("o-1", 3)), id)
    assertEquals(
      id.parts.map(parts => (parts.kind, parts.bucket)),
      Some((IdKind.Deterministic, Bucket.ofKey(PositionId.Line("o-1", 2))))
    )
  }

  test("makes different identifiers of keys of different classes with the same fields") {
    assertNotEquals(PositionId.ofKey(PositionId.Labelled("o-1", 2)), PositionId.ofKey(PositionId.Line("o-1", 2)))
  }

  test("puts a deterministic identifier in the bucket its key is routed by") {
    LineId.newIdIn(Bucket(5)).flatMap { line =>
      PositionId.deterministic(PositionId.OnLine(line, 2)).generate.map(id => assertEquals(id.bucket, Some(Bucket(5))))
    }
  }

  test("puts a time-ordered identifier in the bucket of another identifier") {
    val position = PositionId.ofKey(PositionId.Line("o-1", 2))
    LineId.newIdRoutedBy(position).map(id => assertEquals(id.bucket, position.bucket))
  }

  test("routes by the text of an identifier without a bucket") {
    assertEquals(Bucket.of(LineId("known")), Bucket.ofKey("known"))
  }

  test("gives the identifier it was made with") {
    IdGenerator.Identity(LineId("known")).generate.map(id => assertEquals(id, LineId("known")))
  }

  test("reads only identifiers of its own type and kind") {
    LineId.newId.map { id =>
      val position = PositionId.ofKey(PositionId.Line("o-1", 2))
      assertEquals(LineId.parse(id.value), Some(id))
      assertEquals(PositionId.parse(position.value), Some(position))
      assertEquals((LineId.parse(position.value), PositionId.parse(id.value)), (None, None))
      assertEquals(LineId.parse("not an id"), None)
    }
  }

  test("gives a type only the generators of its kind") {
    assert(compileErrors("LineId.ofKey(PositionId.Line(\"o-1\", 2))").nonEmpty)
    assert(compileErrors("PositionId.newId").nonEmpty)
    assert(compileErrors("PositionId.ofKey(\"o-1\")").nonEmpty)
    assert(compileErrors("PositionId.ofKey(OtherPositionId.Line(\"o-1\", 2))").nonEmpty)
    assertEquals((LineId.kind, PositionId.kind), (IdKind.TimeOrdered, IdKind.Deterministic))
  }

  test("makes untyped identifiers of 22 characters without parts") {
    MessageId.newId.map(id => assertEquals((id.value.length, id.parts), (IdCodec.CoreLength, None)))
  }
}
