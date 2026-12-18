package dev.coilix.elasticsearch

/** Finds the alias of the entity type that an index of a hit belongs to. */
object IndexOwner {

  /**
   * The alias among `aliases` that owns the index `index`: the alias itself or the longest alias that `index` continues
   * after `-`, such as `shop-order` for `shop-order-v1` and `shop-order-2026-12`, but `shop-order-line` for
   * `shop-order-line-v1`.
   */
  def of(aliases: List[String], index: String): Option[String] =
    aliases.filter(alias => index == alias || index.startsWith(s"$alias-")).maxByOption(_.length)
}
