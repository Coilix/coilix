package dev.coilix.elasticsearch

/**
 * Numbers of a sequence taken from its counter and not given out yet: from `next` up to `end`, without `end`.
 */
case class SequenceBlock(next: Long, end: Long) {

  /** How many numbers are left. */
  def size: Long = end - next

  /** The block without its first `count` numbers, and these numbers; all of them when there are fewer. */
  def take(count: Long): (SequenceBlock, List[Long]) = {
    val taken = math.min(count, size)
    (copy(next = next + taken), List.tabulate(taken.toInt)(offset => next + offset))
  }
}

/** Blocks of numbers. */
object SequenceBlock {

  /** The block without numbers. */
  val empty: SequenceBlock = SequenceBlock(0, 0)

  /** The `size` numbers that end with `last`. */
  def endingWith(last: Long, size: Long): SequenceBlock = SequenceBlock(last - size + 1, last + 1)
}
