package dev.coilix.common
package registry
package garage

object DoubledTools extends Registry[Tool](KeyBuilder.of(".*".r)(_ => "same")) {
  override protected def declaredElements: List[Tool] = List(Hammer)
}
