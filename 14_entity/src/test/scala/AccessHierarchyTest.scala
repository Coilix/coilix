package dev.coilix.entity

import cats.effect.IO
import dev.coilix.entity.garage.OrderId
import dev.coilix.entity.garage.OrderStatus
import dev.coilix.entity.garage.ServiceOrder
import dev.coilix.entity.garage.Vehicle
import dev.coilix.entity.garage.VinId
import java.time.Instant
import munit.CatsEffectSuite

final class AccessHierarchyTest extends CatsEffectSuite {

  private val tree: AccessHierarchy = new AccessHierarchy {
    private val parents = Map("northside" -> "north", "north" -> "fleet", "carrier" -> "fleet")

    override def ancestors(node: AccessNode): IO[List[AccessNode]] =
      IO.pure(List.unfold(node.value)(child => parents.get(child).map(parent => (parent, parent))).reverse.map(AccessNode(_)))
  }

  private val order = ServiceOrder(OrderId("o"), "northside", Some("carrier"), OrderStatus.Open, Instant.EPOCH)

  test("computes the path to the owner and to every participant") {
    tree.accessOf(ServiceOrder, order).assertEquals(
      Access(
        owner            = Some(AccessNode("northside")),
        path             = List("fleet", "north", "northside").map(AccessNode(_)),
        participants     = Set(AccessNode("carrier")),
        participantPaths = Set("fleet", "carrier").map(AccessNode(_))
      )
    )
  }

  test("gives a flat tree paths of one node") {
    AccessHierarchy.flat.accessOf(ServiceOrder, order).map(access => assertEquals(access.path, List(AccessNode("northside"))))
  }

  test("leaves a document without owner without paths") {
    AccessHierarchy.flat
      .accessOf(Vehicle, garage.Vehicle(VinId("v"), "WVWZZZ1KZ6W000001"))
      .assertEquals(Access(None, Nil, Set.empty, Set.empty))
  }
}
