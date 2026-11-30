package dev.coilix.cluster

import cats.effect.IO

/**
 * The replicas of the application as this replica sees them, and the client that calls them. The `cluster` module registers
 * it as the `cluster` bean.
 *
 * With `coilix.cluster.transport = none`, the default, the cluster has only this replica, which is also its coordinator.
 */
trait Cluster {

  /** This replica. */
  def self: Member

  /** The replicas this replica reaches, by their index, this one always included. */
  def members: IO[List[Member]]

  /** The coordinator: the replica with the lowest index among the members. */
  def coordinator: IO[Member]

  /** The client that calls the handlers of the replicas. */
  def client: ClusterClient
}
