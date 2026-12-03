package com.example
package json

import dev.coilix.annotation.Discriminator
import dev.coilix.annotation.TypeName
import dev.coilix.json.JsonObject

@Discriminator("type")
sealed trait Notification derives JsonObject

object Notification {
  @TypeName("email") final case class Email(address: String) extends Notification
  @TypeName(value = "sms", aliases = Array("text")) final case class Sms(phone: String) extends Notification
  case object Silent extends Notification
}
