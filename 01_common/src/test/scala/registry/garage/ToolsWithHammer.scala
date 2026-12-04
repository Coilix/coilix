package dev.coilix.common
package registry
package garage

object ToolsWithHammer extends Registry[Tool](KeyBuilder.lowerCamel) {
  override protected def declaredElements: List[Tool] = List(Hammer)

  override protected def loadFilter(context: RegistryContext): Tool => Boolean =
    tool => context.property("garage.max-weight").forall(limit => tool.weight <= limit.toInt)
}
