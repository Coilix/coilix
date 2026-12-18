package com.example
package entities

import dev.coilix.elasticsearch.testkit.ElasticsearchSuite
import dev.coilix.entity.AccessNode
import dev.coilix.entity.EntityRepository
import dev.coilix.entity.EntityType
import dev.coilix.testkit.CoilixTestSetup

final class OrderDeskTest extends ElasticsearchSuite {

  private given CoilixTestSetup = CoilixTestSetup.forPackages("com.example.entities")

  override def entityTypes: List[EntityType[?, ?]] = List(Order, Product, StockReading)

  elasticsearchTest("numbers the orders of each shop and finds the open ones that a user placed, the latest first") {
    val desk = bean[OrderDesk]
    val line = OrderLine("lamp", 2, BigDecimal(40))
    for {
      first  <- desk.place("pl-gdynia", "ann", "ring twice").value
      second <- desk.place("pl-gdynia", "ann", "leave at the door").value
      other  <- desk.place("de-berlin", "ann", "").value
      added  <- desk.addLine(first.fold(error => fail(error.text.toString), _.id), line).value
      page   <- desk.openOrders("ann", None).value
    } yield {
      assertEquals(List(first, second, other).map(_.map(_.number)), List(Right(1L), Right(2L), Right(1L)))
      assertEquals(added, Right(()))
      assertEquals(page.map(_.items.map(_.entity.number)), Right(List(2L, 1L, 1L)))
      assertEquals(page.map(_.items.flatMap(_.entity.lines)), Right(List(line)))
    }
  }

  elasticsearchTest("keeps the region above the shop in the access of an order") {
    for {
      order  <- bean[OrderDesk].place("pl-gdynia", "ann", "").value
      stored <- bean[EntityRepository].get(order.fold(error => fail(error.text.toString), _.id))
    } yield assertEquals(
      stored.flatMap(_.document.access).map(_.path),
      Some(List(AccessNode("poland"), AccessNode("pl-gdynia")))
    )
  }

  elasticsearchTest("loads readings in batches and reads all of them as a stream") {
    val history = bean[StockHistory]
    for {
      loaded <- history.load("lamp", fs2.Stream(7, 3, 9))
      lowest <- history.lowest("lamp")
    } yield assertEquals((loaded, lowest), (3L, Some(3)))
  }

  elasticsearchTest("finds a product and its readings together by the sku they share") {
    for {
      _     <- bean[EntityRepository].insert(Product.of("lamp", "Desk lamp")).value
      _     <- bean[StockHistory].load("lamp", fs2.Stream(7, 3))
      _     <- bean[StockHistory].load("chair", fs2.Stream(1))
      found <- bean[SkuLookup].everythingAbout("lamp").value
    } yield assertEquals(
      found.map(_.map {
        case product: Product => product.name
        case other => other.entityType.name
      }.sorted),
      Right(List("Desk lamp", "stock-reading", "stock-reading"))
    )
  }
}
