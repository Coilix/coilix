package com.example
package entities

import dev.coilix.annotation.Service
import dev.coilix.common.EitherIO
import dev.coilix.entity.EntityRepository
import dev.coilix.entity.RepositoryError
import dev.coilix.entity.Search

@Service
case class SkuLookup(entities: EntityRepository) {

  def everythingAbout(sku: String): EitherIO[RepositoryError, List[Stocked]] =
    entities.searchAll[Stocked](List(Product, StockReading), Search(Stocked.sku === sku)).map(_.items.map(_.entity))
}
