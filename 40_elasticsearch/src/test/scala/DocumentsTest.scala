package dev.coilix.elasticsearch

import dev.coilix.elasticsearch.shipping.Depot
import dev.coilix.elasticsearch.shipping.DepotId
import dev.coilix.elasticsearch.shipping.Shipment
import dev.coilix.elasticsearch.shipping.ShipmentId
import dev.coilix.entity.Access
import dev.coilix.entity.AccessNode
import dev.coilix.entity.DocumentInfo
import dev.coilix.entity.Revision
import dev.coilix.entity.Stored
import io.circe.Json
import io.circe.parser.parse
import java.time.Instant
import munit.CatsEffectSuite

final class DocumentsTest extends CatsEffectSuite {

  private def json(text: String): Json = parse(text).fold(error => fail(error.getMessage), identity)

  private val access =
    Access(
      Some(AccessNode("warsaw")),
      List(AccessNode("poland"), AccessNode("warsaw")),
      Set(AccessNode("dhl")),
      Set(AccessNode("dhl"))
    )

  private val info = DocumentInfo(
    createdAt  = Some(Instant.parse("2026-12-01T10:00:00Z")),
    createdBy  = Some("anna"),
    modifiedAt = None,
    modifiedBy = None,
    access     = Some(access),
    revision   = None,
    index      = None
  )

  test("writes the entity with the fields of the framework under document and reads it back with the revision and index") {
    val shipment = Shipment(ShipmentId("s-1"), "warsaw", 3)
    val source   = DocumentCodec.sourceOf(Shipment, "s-1", shipment, info).fold(fail(_), identity)
    assertEquals(
      source,
      json("""{"id": "s-1", "depot": "warsaw", "parcels": 3,
               "document": {"id": "s-1", "createdAt": "2026-12-01T10:00:00Z", "createdBy": "anna",
                            "access": {"owner": "warsaw", "path": ["poland", "warsaw"],
                                       "participants": ["dhl"], "participantPaths": ["dhl"]}}}""")
    )
    val hit      = Json.obj(
      "_index"        -> Json.fromString("shipment-2026-12"),
      "_seq_no"       -> Json.fromLong(7),
      "_primary_term" -> Json.fromLong(2),
      "_version"      -> Json.fromLong(8),
      "_source"       -> source
    )
    assertEquals(
      DocumentCodec.storedOf(Shipment, hit),
      Right(Stored(shipment, info.copy(revision = Some(Revision(7, 2, 8)), index = Some("shipment-2026-12"))))
    )
  }

  test("reads a hit without a revision or fields of the framework, and rejects one without _source") {
    val hit = json("""{"_source": {"id": "d-1", "city": "Gdansk"}}""")
    assertEquals(
      DocumentCodec.storedOf(Depot, hit).map(stored => (stored.entity, stored.document.revision, stored.document.access)),
      Right((Depot(DepotId("d-1"), "Gdansk"), None, None))
    )
    assert(DocumentCodec.storedOf(Depot, json("""{"_id": "d-1"}""")).isLeft)
  }

  test("names the indexes of a type by its alias, and writes a partitioned type to the partition of the time of its id") {
    val partitioned = EntityIndex(Shipment, "app-shipment")
    val single      = EntityIndex(Depot, "app-depot")
    assertEquals((single.firstIndex, single.pattern, single.template), ("app-depot-v1", "app-depot-*", "app-depot"))
    assertEquals(partitioned.indexAt(Instant.parse("2026-12-17T08:00:00Z")), "app-shipment-2026-12")
    assertEquals(single.indexAt(Instant.parse("2026-12-17T08:00:00Z")), "app-depot")
    assertEquals(single.indexOf(DepotId.ofKey("gdansk")), "app-depot")
    ShipmentId.newId.map { id =>
      assertEquals(partitioned.indexOf(id), partitioned.indexAt(id.createdAt.getOrElse(fail("no time in a time-ordered id"))))
    }
  }

  test("creates new documents and replaces stored ones in the index they were read from, checking their revision") {
    val index    = EntityIndex(Shipment, "app-shipment")
    val shipment = Shipment(ShipmentId("s-1"), "warsaw", 3)
    val created  = BulkOperation.create(Shipment, index, shipment, info)
    assertEquals((created.action, created.revision, created.target), ("create", None, "app-shipment"))
    val stored   = Stored(shipment, info.copy(revision = Some(Revision(7, 2, 8)), index = Some("app-shipment-2026-11")))
    val replaced = BulkOperation.replace(Shipment, index, shipment.copy(parcels = 4), info, stored)
    assertEquals((replaced.action, replaced.revision, replaced.target), ("index", Some(Revision(7, 2, 8)), "app-shipment-2026-11"))
  }

  test("counts the bytes of bulk lines in UTF-8, with their two line ends") {
    val lines = BulkLines(
      BulkOperation("ł", "x", info, None, "app"),
      Json.obj("create" -> Json.obj("_id" -> Json.fromString("ł"))),
      Json.obj("city"   -> Json.fromString("Łódź"))
    )
    assertEquals(
      lines.bytes,
      ("""{"create":{"_id":"ł"}}""".getBytes("UTF-8").length + """{"city":"Łódź"}""".getBytes("UTF-8").length + 2).toLong
    )
  }
}
