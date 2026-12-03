package dev.coilix.common
package shape

import munit.FunSuite

class ShapeTest extends FunSuite {

  private case class Part(code: String, stock: Int)

  test("keeps the described changes in order") {
    val shape = Shape[Part]
      .removeField(_.stock, readAs = 0)
      .renameField(_.code, "sku")
      .addField("kind", _ => "part")
    assertEquals(
      shape.steps.map {
        case ShapeStep.RemoveField(field, readAs) => s"remove ${field(Part("A1", 7))} as $readAs"
        case ShapeStep.RenameField(field, name)   => s"rename ${field(Part("A1", 7))} to $name"
        case ShapeStep.AddField(name, value)      => s"add $name = ${value(Part("A1", 7))}"
        case ShapeStep.BeforeEncode(_)            => "before"
        case ShapeStep.AfterDecode(_)             => "after"
      },
      List("remove 7 as Some(0)", "rename A1 to sku", "add kind = part")
    )
  }

  test("applies the changes of values") {
    val shape = Shape[Part].beforeEncode(_.copy(stock = 0)).afterDecode(_.copy(code = "B2"))
    val parts = shape.steps.collect {
      case ShapeStep.BeforeEncode(change) => change(Part("A1", 7))
      case ShapeStep.AfterDecode(change)  => change(Part("A1", 7))
    }
    assertEquals(parts, List(Part("A1", 0), Part("B2", 7)))
  }
}
