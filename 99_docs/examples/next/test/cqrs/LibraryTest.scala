package com.example
package cqrs

import dev.coilix.cqrs.ChangeKind
import dev.coilix.cqrs.CommandBus
import dev.coilix.cqrs.CommandFailure
import dev.coilix.cqrs.CommandOrigin
import dev.coilix.cqrs.CommandSource
import dev.coilix.security.Principal
import dev.coilix.testkit.CoilixIOSuite
import dev.coilix.testkit.CoilixTestSetup
import munit.CatsEffectSuite

final class LibraryTest extends CatsEffectSuite with CoilixIOSuite {
  private given CoilixTestSetup = CoilixTestSetup.forPackages("com.example.cqrs")

  coilixTest("adds a book and lends it once") {
    val bus = bean[CommandBus]
    for {
      origin <- CommandOrigin.of(Some(Principal("ann", "Ann")), CommandSource.Code)
      added  <- bus.send(AddBook("978-0", "Dune"), origin).value
      lent   <- bus.send(LendBook("978-0"), origin).value
      again  <- bus.send(LendBook("978-0"), origin).value
    } yield {
      assertEquals(added.map(_.change.kind), Right(ChangeKind.Created))
      assertEquals(lent.map(_.change.after.flatMap(_.borrower)), Right(Some("ann")))
      assertEquals(again.map(_.key), Left(CommandFailure.Rejected(LibraryMessages.lent.message)))
    }
  }
}
