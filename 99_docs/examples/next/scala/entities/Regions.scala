package com.example
package entities

import cats.effect.IO
import dev.coilix.annotation.Component
import dev.coilix.entity.AccessHierarchy
import dev.coilix.entity.AccessNode

@Component
case class Regions() extends AccessHierarchy {

  override def ancestors(node: AccessNode): IO[List[AccessNode]] =
    IO.pure(if (node.value.startsWith("pl-")) List(AccessNode("poland")) else Nil)
}
