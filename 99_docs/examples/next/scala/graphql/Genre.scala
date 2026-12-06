package com.example
package graphql

import dev.coilix.annotation.EnumName
import dev.coilix.annotation.Enumerated

@Enumerated
enum Genre {
  @EnumName("novel") case Novel
  @EnumName("poetry") case Poetry
}
