package dev.coilix.common
package registry
package garage

import dev.coilix.annotation.Registered

@Registered
object Tools extends Registry[Tool](KeyBuilder.lowerCamel)
