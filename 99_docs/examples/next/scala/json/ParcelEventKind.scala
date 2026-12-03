package com.example
package json

import dev.coilix.annotation.EnumName
import dev.coilix.annotation.Enumerated

@Enumerated
enum ParcelEventKind {
  @EnumName("scanned") case Scanned
  @EnumName("delivered") case Delivered
}
