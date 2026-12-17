package dev.coilix.elasticsearch.testkit

import cats.effect.Resource
import dev.coilix.common.ResourceIO
import dev.coilix.elasticsearch.EntityIndexes
import dev.coilix.entity.Entities
import dev.coilix.entity.EntityType
import dev.coilix.entity.RegisteredSequences
import dev.coilix.entity.Sequence
import dev.coilix.testkit.CoilixTestSetup

/**
 * Runs test contexts on a real Elasticsearch: each gets indexes of its own on one node in a container, so tests do not see
 * the documents of each other. [[dev.coilix.elasticsearch.testkit.ElasticsearchSuite]] registers munit tests that do it, and
 * this object gives the setup to other code:
 *
 * ```scala
 * import dev.coilix.elasticsearch.testkit.ElasticsearchTestkit.*
 *
 * setup.withElasticsearch(List(Order)).use(_.useIO {
 *   bean[OrderDesk].open(basket).value
 * })
 * ```
 */
object ElasticsearchTestkit {

  extension (setup: CoilixTestSetup) {

    /**
     * This setup with its clusters on the test node and the indexes of `types` and `sequences` ready there under a prefix of
     * its own, removed when the resource is released. Every cluster that the types and sequences name leads to the node.
     *
     * @param types
     *   the entity types the test uses, all registered ones by default; fewer types start faster
     * @param sequences
     *   the sequences the test uses, all registered ones by default
     */
    def withElasticsearch(
      types:     List[EntityType[?, ?]] = Entities.all,
      sequences: List[Sequence]         = RegisteredSequences.all
    ): ResourceIO[CoilixTestSetup] =
      for {
        run     <- ElasticsearchTestRun.resource((types.map(_.cluster) ++ sequences.map(_.cluster)).distinct)
        indexes <- Resource.eval(run.install(types, sequences))
      } yield setup.withProperties(run.properties*).replaceBean[EntityIndexes](indexes)
  }
}
