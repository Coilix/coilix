package dev.coilix.demo
package workshop

import dev.coilix.annotation.EnumName
import dev.coilix.annotation.EnumOther
import dev.coilix.annotation.Enumerated

/**
 * What a service job does. The enum is open: a task the workshop adds on its own, such as `wheel-alignment`, is kept as
 * `Other` and written back by its name.
 */
@Enumerated(ignoreCase = true)
enum ServiceTask {

  /** Replaces pads or discs. */
  @EnumName("brakes") case Brakes

  /** Changes the oil and its filter. */
  @EnumName("oil") case Oil

  /** The periodic inspection. */
  @EnumName("inspection") case Inspection

  /** A task without its own case. */
  @EnumOther case Other(name: String)
}
