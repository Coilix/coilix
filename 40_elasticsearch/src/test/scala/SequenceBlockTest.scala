package dev.coilix.elasticsearch

import munit.FunSuite

final class SequenceBlockTest extends FunSuite {

  test("holds the numbers that end with the value of the counter") {
    assertEquals(SequenceBlock.endingWith(30, 10), SequenceBlock(21, 31))
    assertEquals(SequenceBlock.endingWith(30, 10).size, 10L)
  }

  test("gives out its first numbers and keeps the rest") {
    assertEquals(SequenceBlock(21, 31).take(3), (SequenceBlock(24, 31), List(21L, 22L, 23L)))
  }

  test("gives out all numbers when there are fewer than asked for") {
    assertEquals(SequenceBlock(30, 31).take(5), (SequenceBlock(31, 31), List(30L)))
    assertEquals(SequenceBlock.empty.take(5), (SequenceBlock.empty, Nil))
  }
}
