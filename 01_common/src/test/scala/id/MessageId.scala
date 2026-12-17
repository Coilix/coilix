package dev.coilix.common
package id

case class MessageId(value: String) extends AnyVal with Identifier

object MessageId extends UntypedIdType[MessageId]
