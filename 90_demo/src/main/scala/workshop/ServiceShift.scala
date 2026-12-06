package dev.coilix.demo
package workshop

/**
 * The context of the GraphQL queries of [[dev.coilix.demo.workshop.ServiceJobsGraph]]: the jobs open when the query
 * started.
 *
 * @param jobs
 *   the open jobs
 */
final case class ServiceShift(jobs: List[ServiceJobView])
