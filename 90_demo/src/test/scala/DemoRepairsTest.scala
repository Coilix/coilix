package dev.coilix.demo

import dev.coilix.cqrs.ChangeKind
import dev.coilix.cqrs.CommandFailure
import dev.coilix.demo.repairs.AddWork
import dev.coilix.demo.repairs.CancelRepair
import dev.coilix.demo.repairs.CloseRepair
import dev.coilix.demo.repairs.Invoice
import dev.coilix.demo.repairs.OpenRepair
import dev.coilix.demo.repairs.RepairBoard
import dev.coilix.demo.repairs.RepairDesk
import dev.coilix.demo.repairs.RepairEvent
import dev.coilix.demo.repairs.RepairMessages
import dev.coilix.demo.repairs.RepairOrder
import dev.coilix.demo.repairs.RepairStatus
import dev.coilix.demo.repairs.RepairStore
import dev.coilix.security.Principal
import dev.coilix.testkit.CoilixIOSuite
import dev.coilix.testkit.CoilixTestSetup
import munit.CatsEffectSuite

final class DemoRepairsTest extends CatsEffectSuite with CoilixIOSuite {
  private given CoilixTestSetup = CoilixTestSetup.forApplication[DemoApplication.type]

  private val vin = "WVWZZZ1KZ6W000001"

  private def customer(id: String): Principal = Principal(id, id, realmRoles = Set("customer"))

  coilixTest("works on a repair order through the command line, and closing it issues the invoice as a follow-up command") {
    val desk = bean[RepairDesk]
    for {
      _       <- desk.send(OpenRepair("r1", vin, "ann"))
      _       <- desk.send(AddWork("r1", "oil"))
      again   <- desk.send(AddWork("r1", "oil"))
      _       <- desk.send(AddWork("r1", "brakes"))
      closed  <- desk.send(CloseRepair("r1"))
      invoice <- bean[RepairStore].find("invoice-r1")
      events  <- bean[RepairBoard].events
    } yield {
      assertEquals(again.map(_.change.kind), Right(ChangeKind.NoChange))
      assertEquals(closed.map(_.change.after.map(_.status)), Right(Some(RepairStatus.Closed)))
      assertEquals(invoice, Some(Invoice("invoice-r1", "r1", 2)))
      assertEquals(
        events,
        List(
          RepairEvent.Opened("r1"),
          RepairEvent.WorkAdded("r1", "oil"),
          RepairEvent.WorkAdded("r1", "brakes"),
          RepairEvent.Closed("r1"),
          RepairEvent.Invoiced("invoice-r1")
        )
      )
    }
  }

  coilixTest("refuses a repair order with every broken rule, and closing an order without work") {
    val desk = bean[RepairDesk]
    for {
      invalid <- desk.send(OpenRepair("r2", "short", ""))
      _       <- desk.send(OpenRepair("r2", vin, "ann"))
      empty   <- desk.send(CloseRepair("r2"))
    } yield {
      assertEquals(invalid.map(_.key), Left(CommandFailure.Invalid(List(RepairMessages.badVin, RepairMessages.noCustomer))))
      assertEquals(
        empty.map(_.key),
        Left(CommandFailure.Rejected(RepairMessages.noWork(RepairOrder("r2", vin, "ann", Nil, RepairStatus.Open))))
      )
    }
  }

  coilixTest("lets a customer change only their own repair orders") {
    val desk = bean[RepairDesk]
    for {
      _     <- desk.send(OpenRepair("r3", vin, "ann"))
      other <- desk.send(AddWork("r3", "wipers"), Some(customer("bob")))
      own   <- desk.send(AddWork("r3", "wipers"), Some(customer("ann")))
    } yield {
      assertEquals(other.map(_.key), Left(CommandFailure.Forbidden("r3")))
      assertEquals(own.map(_.change.kind), Right(ChangeKind.Updated))
    }
  }

  coilixTest("cancels an open repair order, and cancelling it again changes nothing") {
    val desk = bean[RepairDesk]
    for {
      _      <- desk.send(OpenRepair("r4", vin, "ann"))
      first  <- desk.send(CancelRepair("r4"))
      second <- desk.send(CancelRepair("r4"))
      stored <- bean[RepairStore].find("r4")
    } yield {
      assertEquals((first.map(_.change.kind), second.map(_.change.kind)), (Right(ChangeKind.Deleted), Right(ChangeKind.NoChange)))
      assertEquals(stored, None)
    }
  }

  coilixTest("loads the order again and retries when another replica saved it first") {
    val desk = bean[RepairDesk]
    for {
      _      <- desk.send(OpenRepair("r5", vin, "ann"))
      _      <- bean[RepairStore].interfere(2)
      added  <- desk.send(AddWork("r5", "tyres"))
      stored <- bean[RepairStore].find("r5")
    } yield {
      assertEquals(added.map(_.change.kind), Right(ChangeKind.Updated))
      assertEquals(stored.collect { case order: RepairOrder => order.work }, Some(List("tyres")))
    }
  }
}
