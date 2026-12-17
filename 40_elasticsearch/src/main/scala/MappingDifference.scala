package dev.coilix.elasticsearch

/**
 * How the mappings of the indexes behind an alias differ from the mapping of the entity type: fields they lack and fields
 * whose updatable parameters differ, which a new mapping fixes, and conflicts, which only a reindex fixes.
 */
case class MappingDifference(missing: List[String], changed: List[String], conflicts: List[FieldConflict]) {

  /** Whether a new mapping put on the indexes would change nothing. */
  def current: Boolean = missing.isEmpty && changed.isEmpty
}

/** Compares mappings. */
object MappingDifference {

  /** How each of the mappings `actual` differs from `expected`. */
  def of(expected: Map[String, FieldShape], actual: List[Map[String, FieldShape]]): MappingDifference = {
    val present   = for {
      mapping        <- actual
      (path, wanted) <- expected.toList
      found          <- mapping.get(path)
    } yield (path, wanted, found)
    MappingDifference(
      missing   = actual.flatMap(mapping => expected.keys.filterNot(mapping.contains)).distinct.sorted,
      changed   = present.collect { case (path, wanted, found) if wanted.updatable != found.updatable => path }.distinct.sorted,
      conflicts = present.flatMap((path, wanted, found) => FieldConflict.between(path, wanted, found)).distinct
        .sortBy(conflict => (conflict.path, conflict.parameter))
    )
  }
}
