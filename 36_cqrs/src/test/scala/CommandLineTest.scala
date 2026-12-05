package dev.coilix.cqrs

import cats.effect.IO
import cats.effect.Ref
import dev.coilix.common.i18n.Message
import dev.coilix.cqrs.shop.AddProduct
import dev.coilix.cqrs.shop.Cart
import dev.coilix.cqrs.shop.CheckedRename
import dev.coilix.cqrs.shop.Product
import dev.coilix.cqrs.shop.PutInCart
import dev.coilix.cqrs.shop.RemoveCart
import dev.coilix.cqrs.shop.Reprice
import dev.coilix.cqrs.shop.TestShop
import munit.CatsEffectSuite

final class CommandLineTest extends CatsEffectSuite {

  test("creates a state, enriches the outcome and runs the effects") {
    for {
      shop    <- TestShop.create
      result  <- shop.send(AddProduct("p1", "Tea", 5))
      stored  <- shop.store.state("p1")
      journal <- shop.journal.get
    } yield {
      assertEquals(result.map(_.change), Right(Change(None, Some(Product("p1", "Tea", 5)), ChangeKind.Created)))
      assertEquals(result.map(_.outcome.notes), Right(List("kind:Created")))
      assertEquals(result.map(_.key), Right("p1"))
      assertEquals((stored, journal), (Some(Product("p1", "Tea", 5)), List("p1:Created")))
    }
  }

  test("reports every broken rule of the command before loading anything") {
    for {
      shop   <- TestShop.create
      result <- shop.send(AddProduct("p1", "", -1))
      writes <- shop.store.writes.get
    } yield {
      assertEquals(result.map(_.key), Left(CommandFailure.Invalid(List(AddProduct.negativePrice, AddProduct.blankName))))
      assertEquals(writes, Nil)
    }
  }

  test("a creation over an existing state aborts, updates or replaces it as the command says") {
    for {
      shop     <- TestShop.create
      _        <- shop.store.seed(Product("p1", "Tea", 5))
      aborted  <- shop.send(AddProduct("p1", "Coffee", 7))
      updated  <- shop.send(AddProduct("p1", "Coffee", 7, OnExist.UpdateIfExist))
      replaced <- shop.send(AddProduct("p1", "Coffee", 8, OnExist.Replace))
    } yield {
      assertEquals(aborted.map(_.key), Left(CommandFailure.AlreadyExists("p1")))
      assertEquals(updated.map(_.change.after), Right(Some(Product("p1", "Tea", 7))))
      assertEquals(updated.map(_.change.kind), Right(ChangeKind.Updated))
      assertEquals(replaced.map(_.change.after), Right(Some(Product("p1", "Coffee", 8))))
    }
  }

  test("an update needs a state of the type of the command under its key") {
    for {
      shop      <- TestShop.create
      _         <- shop.store.seed(Cart("c1", Nil))
      missing   <- shop.send(Reprice("p9", 1))
      otherType <- shop.send(Reprice("c1", 1))
    } yield {
      assertEquals(missing.map(_.key), Left(CommandFailure.NotFound("p9")))
      assertEquals(otherType.map(_.key), Left(CommandFailure.NotFound("c1")))
    }
  }

  test("an equal state is no change and is not written, but the effects still run") {
    for {
      shop    <- TestShop.create
      _       <- shop.store.seed(Product("p1", "Tea", 5))
      result  <- shop.send(Reprice("p1", 5))
      writes  <- shop.store.writes.get
      journal <- shop.journal.get
    } yield {
      assertEquals(result.map(_.change.kind), Right(ChangeKind.NoChange))
      assertEquals((writes, journal), (Nil, List("p1:NoChange")))
    }
  }

  test("the logic and the validation of a command can refuse it, and a refused validation skips the logic") {
    for {
      shop     <- TestShop.create
      _        <- shop.store.seed(Product("p1", "Tea", 5))
      calls    <- Ref.of[IO, Int](0)
      free     <- shop.send(Reprice("p1", -1))
      reserved <- shop.send(CheckedRename("p1", "reserved", calls))
      renamed  <- shop.send(CheckedRename("p1", "Green tea", calls))
      count    <- calls.get
    } yield {
      assertEquals(free.map(_.key), Left(CommandFailure.Rejected(Message("shop.free", "No free products"))))
      assertEquals(reserved.map(_.key), Left(CommandFailure.Rejected(Message("shop.reserved", "Reserved"))))
      assertEquals(renamed.map(_.change.after), Right(Some(Product("p1", "Green tea", 5))))
      assertEquals(count, 1)
    }
  }

  test("a deletion removes the state, and a missing state fails or is no change as the command says") {
    for {
      shop    <- TestShop.create
      _       <- shop.store.seed(Cart("c1", List("tea")))
      deleted <- shop.send(RemoveCart("c1"))
      stored  <- shop.store.state("c1")
      missing <- shop.send(RemoveCart("c2"))
      quiet   <- shop.send(RemoveCart("c2", quietly = true))
    } yield {
      assertEquals(deleted.map(_.change), Right(Change(Some(Cart("c1", List("tea"))), None, ChangeKind.Deleted)))
      assertEquals(stored, None)
      assertEquals(missing.map(_.key), Left(CommandFailure.NotFound("c2")))
      assertEquals(quiet.map(_.change.kind), Right(ChangeKind.NoChange))
    }
  }

  test("an upsert creates the state and then changes it") {
    for {
      shop    <- TestShop.create
      created <- shop.send(PutInCart("c1", "tea"))
      updated <- shop.send(PutInCart("c1", "milk"))
    } yield {
      assertEquals(created.map(_.change.kind), Right(ChangeKind.Created))
      assertEquals(updated.map(_.change.after), Right(Some(Cart("c1", List("tea", "milk")))))
    }
  }

  test("the access guard refuses the command before its logic and leaves the state as it was") {
    for {
      shop   <- TestShop.create
      _      <- shop.store.seed(Product("p1", "Tea", 5))
      result <- shop.send(Reprice("p1", 9), principal = Some("intruder"))
      stored <- shop.store.state("p1")
    } yield {
      assertEquals(result.map(_.key), Left(CommandFailure.Forbidden("p1")))
      assertEquals(stored, Some(Product("p1", "Tea", 5)))
    }
  }

  test("a conflict runs the command again from the loading while tries are left") {
    for {
      shop      <- TestShop.create
      _         <- shop.store.seed(Product("p1", "Tea", 5))
      _         <- shop.store.conflicts.set(2)
      retried   <- shop.send(Reprice("p1", 6))
      _         <- shop.store.conflicts.set(3)
      exhausted <- shop.send(Reprice("p1", 7))
      _         <- shop.store.conflicts.set(1)
      caller    <- shop.sendWith(Reprice("p1", 8), ConflictRetry.none)
      _         <- shop.store.conflicts.set(1)
      command   <- shop.sendWith(Reprice("p1", 9, Some(ConflictRetry(maxAttempts = 2))), ConflictRetry.none)
      stored    <- shop.store.state("p1")
    } yield {
      assertEquals(retried.map(_.change.after), Right(Some(Product("p1", "Tea", 6))))
      assertEquals(exhausted.map(_.key), Left(CommandFailure.Conflict("p1")))
      assertEquals(caller.map(_.key), Left(CommandFailure.Conflict("p1")))
      assertEquals(command.map(_.change.after), Right(Some(Product("p1", "Tea", 9))))
      assertEquals(stored, Some(Product("p1", "Tea", 9)))
    }
  }

  test("a conflict with the stored version is retried with the state saved in the meantime") {
    for {
      shop   <- TestShop.create
      _      <- shop.store.seed(Product("p1", "Tea", 5))
      first  <- shop.send(Reprice("p1", 6))
      second <- shop.send(AddProduct("p1", "Tea", 7, OnExist.UpdateIfExist))
      stored <- shop.store.states.get.map(_.get("p1"))
    } yield {
      assertEquals((first.isRight, second.isRight), (true, true))
      assertEquals(stored, Some(Loaded(Product("p1", "Tea", 7), Some(Version("3")))))
    }
  }

  test("failed effects keep the saved state and fail with effectsFailed unless they are recovered") {
    for {
      shop      <- TestShop.create
      failed    <- shop.send(PutInCart("c1", "tea", List("break")))
      stored    <- shop.store.state("c1")
      recovered <- shop.send(PutInCart("c2", "tea", List("break", "recover")))
      journal   <- shop.journal.get
    } yield {
      assertEquals(
        failed.map(_.key),
        Left(CommandFailure.EffectsFailed("c1", CommandFailure.Rejected(Message("shop.broken", "Broken"))))
      )
      assertEquals(stored, Some(Cart("c1", List("tea"))))
      assertEquals(recovered.map(_.key), Right("c2"))
      assertEquals(journal, List("c2:later"))
    }
  }

  test("a command without a command line fails the run") {
    CommandOrigin
      .of(None, CommandSource.Code)
      .flatMap(origin => DefaultCommandBus(Nil, CqrsSettings(), CqrsInstruments.noop).send(Reprice("p1", 1), origin).value)
      .attempt
      .map(result =>
        assertEquals(
          result.left.toOption.map(_.getMessage),
          Some(s"The command Reprice has no command line for the states of type ${classOf[shop.Record].getName}")
        )
      )
  }
}
