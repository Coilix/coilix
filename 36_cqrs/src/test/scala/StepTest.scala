package dev.coilix.cqrs

import cats.data.EitherT
import cats.effect.IO
import munit.CatsEffectSuite

final class StepTest extends CatsEffectSuite {

  test("turns values, effects and either results into steps") {
    val fromValue:  Step[String, Int] = 1
    val fromIO:     Step[String, Int] = IO.pure(2)
    val fromEither: Step[String, Int] = EitherT.leftT[IO, Int]("no")
    for {
      value  <- fromValue.run.value
      effect <- fromIO.run.value
      either <- fromEither.run.value
      failed <- Step.fail[String, Int]("broken").run.value
    } yield assertEquals((value, effect, either, failed), (Right(1), Right(2), Left("no"), Left("broken")))
  }
}
