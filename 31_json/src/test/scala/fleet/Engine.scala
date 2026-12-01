package dev.coilix.json
package fleet

enum Engine derives JsonObject {
  case Hybrid(range: Int)
  case Manual
}
