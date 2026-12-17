package com.example
package entities

import cats.data.EitherT
import cats.syntax.all.*
import dev.coilix.annotation.Service
import dev.coilix.common.EitherIO
import dev.coilix.entity.Cursor
import dev.coilix.entity.EntityRepository
import dev.coilix.entity.Page
import dev.coilix.entity.PageResult
import dev.coilix.entity.RepositoryError
import dev.coilix.entity.Search
import dev.coilix.entity.SequenceScope
import dev.coilix.entity.Sequences

@Service
case class OrderDesk(entities: EntityRepository, sequences: Sequences) {

  def place(shop: String, placedBy: String, note: String): EitherIO[RepositoryError, Order] =
    for {
      id     <- EitherT.liftF(OrderId.newId)
      number <- EitherT.liftF(sequences.next(OrderNumbers)(using SequenceScope.tenant(shop)))
      order   = Order(id, number, shop, placedBy, note, OrderStatus.Open, Nil)
      _      <- entities.insert(order)
    } yield order

  def addLine(id: OrderId, line: OrderLine): EitherIO[RepositoryError, Unit] =
    entities.modify(id)(order => order.copy(lines = order.lines :+ line)).void

  def openOrders(placedBy: String, after: Option[Cursor]): EitherIO[RepositoryError, PageResult[Order]] =
    entities.search(
      Order,
      Search(
        Order.placedBy === placedBy && Order.status === OrderStatus.Open,
        List(Order.number.descending),
        Page.First(20, after)
      )
    )
}
