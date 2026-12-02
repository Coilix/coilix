package dev.coilix.config
package fixture

final case class Overrides(
  replicas: Option[Int]      = None,
  enabled:  Option[Boolean]  = None,
  ratio:    Option[Double]   = None,
  shards:   List[Int]        = Nil,
  name:     Option[String]   = None,
  weights:  Map[String, Int] = Map.empty,
  label:    Option[Any]      = None
)
