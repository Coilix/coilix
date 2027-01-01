package dev.coilix.warts

import munit.FunSuite
import org.wartremover.test.WartTestTraverser

final class StringConcatenationTest extends FunSuite {
  private val reported = List(s"[wartremover:StringConcatenation] ${StringConcatenation.message}")

  private val name = "pump"

  private val count = 3

  test("reports + of two texts, also without a literal") {
    assertEquals(WartTestTraverser(StringConcatenation)(name + name).errors, reported)
    assertEquals(WartTestTraverser(StringConcatenation)(name + ": on").errors, reported)
    assertEquals(WartTestTraverser(StringConcatenation)(List("a").map(text => text + name)).errors, reported)
  }

  test("reports + of a text with a value of another type") {
    assertEquals(WartTestTraverser(StringConcatenation)("" + count).errors, reported)
    assertEquals(WartTestTraverser(StringConcatenation)(name + Label("x")).errors, reported)
  }

  test("reports + of a character with a text") {
    assertEquals(WartTestTraverser(StringConcatenation)('a' + name).errors, reported)
  }

  test("reports a chain once and a text joined inside an operand separately") {
    assertEquals(WartTestTraverser(StringConcatenation)(name + ": " + count + " pcs").errors, reported)
    assertEquals(WartTestTraverser(StringConcatenation)(name + List(name + "x").mkString).errors, reported ++ reported)
  }

  test("does not report interpolation, adding numbers, collections and + of other types") {
    val result = WartTestTraverser(StringConcatenation) {
      val texts  = "first" +: List(s"$name: $count") :+ "last"
      val labels = Map("a" -> 1) + ("b" -> (count + 2))
      (texts ++ labels.keys, 'a' + 1, Set(name) + "x", Label("a") + Label("b"))
    }
    assertEquals(result.errors, Nil)
  }

  test("does not report the methods that the compiler writes for enums") {
    val result = WartTestTraverser(StringConcatenation) {
      object Valves {
        enum Valve { case Open, Closed }
        enum Pump { case Idle; case Running(speed: Int) }
      }
      (Valves.Valve.valueOf("Open"), Valves.Pump.fromOrdinal(0))
    }
    assertEquals(result.errors, Nil)
  }

  test("skips a definition that suppresses the wart") {
    val result = WartTestTraverser(StringConcatenation) {
      @SuppressWarnings(Array("dev.coilix.warts.StringConcatenation"))
      def joined: String = name + "x"
      joined
    }
    assertEquals(result.errors, Nil)
  }
}
