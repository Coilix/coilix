package dev.coilix.cqrs

import dev.coilix.common.registry.RegistryContext
import dev.coilix.common.registry.RegistryException
import dev.coilix.cqrs.shop.Record
import dev.coilix.cqrs.shop.TestShop
import munit.CatsEffectSuite
import scala.reflect.ClassTag

final class CommandsTest extends CatsEffectSuite {

  test("registers the command types under kebab case names") {
    assertEquals(Commands.keys, List("add-product", "reprice"))
  }

  test("accepts commands whose states have exactly one command line") {
    TestShop.create.flatMap(shop => Commands.init(LinesContext(List(shop.line)))).map(_ => assertEquals(Commands.all.size, 2))
  }

  test("accepts a context without command lines, which does not use commands") {
    Commands.init(LinesContext(Nil)).map(_ => assertEquals(Commands.all.size, 2))
  }

  test("stops the start when the states of a command have no command line or more than one") {
    for {
      shop      <- TestShop.create
      missing   <- Commands.init(LinesContext(List(OtherLine))).attempt
      ambiguous <- Commands.init(LinesContext(List(shop.line, shop.line))).attempt
    } yield {
      val record = classOf[Record].getName
      assertEquals(
        messagesOf(missing),
        List(
          s"The command add-product has no command line for the states of type $record",
          s"The command reprice has no command line for the states of type $record"
        )
      )
      assertEquals(
        messagesOf(ambiguous).headOption,
        Some(s"The command add-product has more than one command line for the states of type $record")
      )
    }
  }

  private def messagesOf(result: Either[Throwable, Unit]): List[String] =
    result.left.toOption.collect { case error: RegistryException => error.errors.map(_.text.default) }.getOrElse(Nil)

  private object OtherLine extends AnyCommandLine {
    override def stateBase: Class[?] = classOf[String]
  }

  private case class LinesContext(lines: List[AnyCommandLine]) extends RegistryContext {
    override def property(path: String): Option[String] = None

    override def profiles: Set[String] = Set.empty

    override def beans[T: ClassTag]: List[T] = lines.flatMap(summon[ClassTag[T]].unapply)

    override def classLoader: ClassLoader = getClass.getClassLoader
  }
}
