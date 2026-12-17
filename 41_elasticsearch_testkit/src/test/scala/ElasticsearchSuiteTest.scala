package dev.coilix.elasticsearch.testkit

import dev.coilix.context.ConfigurableApplicationContext
import dev.coilix.elasticsearch.testkit.garden.Plant
import dev.coilix.elasticsearch.testkit.garden.PlantId
import dev.coilix.elasticsearch.testkit.garden.PlantNumbers
import dev.coilix.elasticsearch.testkit.garden.Watering
import dev.coilix.elasticsearch.testkit.garden.WateringId
import dev.coilix.entity.EntityRepository
import dev.coilix.entity.Query
import dev.coilix.entity.Search
import dev.coilix.entity.SequenceScope
import dev.coilix.entity.Sequences
import dev.coilix.testkit.CoilixTestSetup

final class ElasticsearchSuiteTest extends ElasticsearchSuite {

  private given CoilixTestSetup = CoilixTestSetup.forPackages("dev.coilix.elasticsearch.testkit.nothing")

  private given SequenceScope = SequenceScope.global

  List("first", "second").foreach { run =>
    elasticsearchTest(s"gives the $run test empty indexes and counters, and shows a write to a search at once") {
      val entities = beanOfRepository
      for {
        before <- entities.count(Plant, Query.All)
        id     <- PlantId.newId
        _      <- entities.insert(Plant(id, "fern")).value
        found  <- entities.search(Plant, Search(Plant.species === "fern")).value
        number <- bean[Sequences].next(PlantNumbers)
      } yield {
        assertEquals((before, number), (0L, 1L))
        assertEquals(found.map(_.items.map(_.entity)), Right(List(Plant(id, "fern"))))
      }
    }
  }

  elasticsearchTest("leads the other clusters of the entity types to the node, with partitions made on the first write") {
    for {
      id     <- WateringId.newId
      _      <- beanOfRepository.insert(Watering(id, 5)).value
      stored <- beanOfRepository.get(id)
    } yield assertEquals(stored.map(_.entity), Some(Watering(id, 5)))
  }

  private def beanOfRepository(using ConfigurableApplicationContext): EntityRepository =
    bean[EntityRepository]
}
