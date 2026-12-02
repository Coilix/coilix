package dev.coilix.json
package fleet

import dev.coilix.annotation.EnumName
import dev.coilix.annotation.EnumOther
import dev.coilix.annotation.Enumerated

@Enumerated
enum Service {
  @EnumName("oil-change") case OilChange
  @EnumName("inspection") case Inspection
  @EnumOther case Other(name: String)
}
