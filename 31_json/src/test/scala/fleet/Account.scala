package dev.coilix.json
package fleet

import dev.coilix.common.shape.Shape
import dev.coilix.config.valuetype.Secret

case class Account(login: String, password: Secret)

object Account {
  given EncoderObject[Account] = EncoderObject.shaped(Shape[Account].removeField(_.password))
}
