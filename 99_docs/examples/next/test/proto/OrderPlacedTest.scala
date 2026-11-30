package com.example
package proto

import dev.coilix.common.proto.ProtoCodec
import dev.coilix.common.proto.ProtoFile
import java.time.Instant
import java.util.UUID

final class OrderPlacedTest extends munit.FunSuite {
  private val order = OrderPlaced(
    UUID.fromString("5d0b5a8e-0c55-4f7a-9d6c-2b1f8e3a4c71"),
    "anna",
    List(OrderLine("tea", 2)),
    Priority.Express,
    Instant.parse("2026-11-30T12:00:00Z"),
    None
  )

  test("the order goes to bytes and back") {
    val codec = ProtoCodec[OrderPlaced]
    assertEquals(codec.decode(codec.encode(order)), Right(order))
  }

  test("the proto file describes the order for other languages") {
    val file = ProtoFile.render("shop.orders", ProtoCodec[OrderPlaced])
    assert(file.contains("message OrderPlaced {\n  string id = 1;"), file)
    assert(file.contains("enum Priority {\n  Normal = 0;\n  Express = 1;\n}"), file)
  }
}
