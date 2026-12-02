package dev.coilix.common

import cats.data.EitherT
import cats.effect.IO
import cats.syntax.all.*
import munit.CatsEffectSuite

final class EitherIOTest extends CatsEffectSuite {

  private def priced(code: String): EitherIO[String, Int] =
    EitherIO.fromOption(Map("oil" -> 40, "brakes" -> 120).get(code), s"no price for $code")

  test("chains steps and stops at the first expected error") {
    val total = for {
      oil    <- priced("oil")
      brakes <- priced("brakes")
      tyres  <- priced("tyres")
    } yield oil + brakes + tyres
    total.value.assertEquals(Left("no price for tyres"))
  }

  test("builds results and errors without naming IO") {
    (
      EitherIO.right[String, Int](1).value,
      EitherIO.left[String, Int]("no").value,
      EitherIO.fromEither(Right[String, Int](2)).value
    ).tupled
      .assertEquals((Right(1), Left("no"), Right(2)))
  }

  test("builds the error of fromOption only when the value is missing") {
    EitherIO.fromOption[String, Int](Some(3), fail("the error was built for a present value")).value.assertEquals(Right(3))
  }

  test("keeps a failure of a lifted IO a failure of the IO, not an expected error") {
    EitherIO.liftF[
      String,
      Int
    ](IO.raiseError(IllegalStateException("broken"))).value.attempt.map(_.left.map(_.getMessage)).assertEquals(Left("broken"))
  }

  test("is the same type as EitherT of IO, so both forms mix") {
    val fromCats: EitherT[IO, String, Int] = EitherIO(IO.pure(Right(5)))
    val back:     EitherIO[String, Int]    = fromCats.map(_ + 1)
    back.value.assertEquals(Right(6))
  }
}
