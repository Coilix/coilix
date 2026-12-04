package dev.coilix.common
package registry
package garage

object StrictTools extends Registry[Tool](KeyBuilder.of("tool-[a-z]+".r)(name => s"tool-${name.toLowerCase}"))
