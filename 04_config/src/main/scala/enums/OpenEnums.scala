package dev.coilix.config
package enums

import dev.coilix.common.ClassTags.runtimeTypeOf
import dev.coilix.common.SourcePosition
import scala.reflect.ClassTag

/**
 * Reports values of open enums where the code meets them.
 *
 * Reading the configuration and JSON reports a name no case knows by itself. `reportIfOther` does the same where the code uses
 * a value, with the file and line of the call, for example before a `match` that handles only the known cases:
 *
 * ```scala
 * import dev.coilix.config.enums.OpenEnums.reportIfOther
 *
 * event.`type`.reportIfOther match {
 *   case EventType.Login => ...
 *   case _               => ...
 * }
 * ```
 */
object OpenEnums {

  extension [E <: AnyRef: ClassTag](value: E) {

    /**
     * Reports `value` to [[dev.coilix.common.unrecognized.UnrecognizedValues]] with the place of the call when it is the
     * [[dev.coilix.annotation.EnumOther]] case of its [[dev.coilix.annotation.Enumerated]] enum, and returns it.
     */
    def reportIfOther(using position: SourcePosition): E = {
      val _ = EnumResolver.default.resolve(runtimeTypeOf[E]).reported(value, position.toString)
      value
    }
  }
}
