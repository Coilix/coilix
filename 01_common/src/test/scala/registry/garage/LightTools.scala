package dev.coilix.common
package registry
package garage

case class LightTools(limit: Int) extends RegistryFilter[Tool] {
  override def accepts(key: String, element: Tool): Boolean = element.weight <= limit
}
