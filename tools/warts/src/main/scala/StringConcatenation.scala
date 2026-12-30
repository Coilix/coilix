package dev.coilix.warts

import org.wartremover.WartTraverser
import org.wartremover.WartUniverse

/**
 * Reports text joined with the `+` operator, which Coilix code writes as `s"..."`, and as `mkString` for the parts of a long text.
 *
 * It reports `+` of a `String` with any value on its right, `+` of a number or a character with a `String` on its right and `+`
 * added to any value by `Predef.any2stringadd`. A chain such as `a + b + c` is reported once. Adding numbers, operators of
 * collections, `+` methods of other types and the `fromOrdinal` and `valueOf` that the compiler writes for an enum are not
 * reported. A definition annotated with `@SuppressWarnings(Array("dev.coilix.warts.StringConcatenation"))` is skipped.
 */
object StringConcatenation extends WartTraverser {

  /** The message reported for every text joined with `+`. */
  val message: String = "Joining text with + is forbidden, use s\"...\" or mkString"

  private val textOwners = Set("java.lang.String", "scala.Predef.any2stringadd", "scala.Predef$.any2stringadd")

  private val primitiveOwners = Set("Byte", "Short", "Char", "Int", "Long", "Float", "Double").map(name => s"scala.$name")

  private val enumMethods = Set("fromOrdinal", "valueOf")

  override def apply(u: WartUniverse): u.Traverser =
    new u.Traverser(this) {
      import q.reflect.*

      override def traverseTree(tree: Tree)(owner: Symbol): Unit =
        tree match {
          case annotated if hasWartAnnotation(annotated) => ()
          case method: DefDef if writtenByCompiler(method.symbol) => ()
          case Concatenation(left, right) => report(tree, left, right)(owner)
          case _                          => super.traverseTree(tree)(owner)
        }

      private def writtenByCompiler(method: Symbol): Boolean =
        enumMethods(method.name) && method.flags.is(Flags.Synthetic)

      private def report(tree: Tree, left: Term, right: Term)(owner: Symbol): Unit = {
        error(tree.pos, message)
        traverseOperands(left, right)(owner)
      }

      private def traverseOperands(left: Term, right: Term)(owner: Symbol): Unit = {
        traverseLeft(left)(owner)
        traverseTree(right)(owner)
      }

      private def traverseLeft(left: Term)(owner: Symbol): Unit =
        left match {
          case Concatenation(first, second) => traverseOperands(first, second)(owner)
          case _                            => traverseTree(left)(owner)
        }

      private object Concatenation {
        def unapply(tree: Tree): Option[(Term, Term)] =
          tree match {
            case Apply(plus @ Select(left, "+"), List(right)) if joinsText(plus.symbol, right) => Some((left, right))
            case _                                                                             => None
          }
      }

      private def joinsText(plus: Symbol, right: Term): Boolean = {
        val owner = plus.maybeOwner.fullName
        textOwners(owner) || (primitiveOwners(owner) && right.tpe.widen <:< TypeRepr.of[String])
      }
    }
}
