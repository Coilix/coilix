package dev.coilix.demo
package records

import dev.coilix.annotation.Bean
import dev.coilix.annotation.ConditionalOnProperty
import dev.coilix.annotation.Configuration
import dev.coilix.demo.workshop.WorkshopProperties
import dev.coilix.entity.AccessHierarchy
import dev.coilix.entity.AccessNode
import dev.coilix.entity.EntityActor

/**
 * What the records of the workshop add to the repository of entities. Like the other beans of the package, they exist only
 * when an Elasticsearch cluster is configured, as in the profile `elasticsearch`, so the demo also runs without one.
 */
@Configuration
@ConditionalOnProperty(name = "coilix.elasticsearch.clusters.default")
final class RecordsConfiguration {

  /** The tree with this workshop in the group Northside. */
  @Bean
  def workshopTree(properties: WorkshopProperties): AccessHierarchy =
    WorkshopTree(AccessNode("northside-group"), Set(AccessNode(properties.name)))

  /** The author of the changes: the front desk, which makes all of them in the demo. */
  @Bean
  def recordsActor(): EntityActor = EntityActor.fixed("front-desk")
}
