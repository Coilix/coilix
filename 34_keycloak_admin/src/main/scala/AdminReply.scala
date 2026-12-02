package dev.coilix.keycloak.admin

import java.nio.charset.StandardCharsets
import scodec.bits.ByteVector

/**
 * An answer of the Admin API, read whole. The read function of a request gets only successful ones.
 *
 * @param status
 *   the HTTP status
 * @param location
 *   the `Location` header of a created resource
 * @param content
 *   the body as bytes, such as a key store
 */
case class AdminReply(status: Int, location: Option[String], content: ByteVector) {

  /** The body as UTF-8 text. */
  def body: String = content.decodeUtf8Lenient
}

/** Builds [[dev.coilix.keycloak.admin.AdminReply]] from text. */
object AdminReply {

  /** An answer whose body is the UTF-8 text `body`. */
  def apply(status: Int, location: Option[String], body: String): AdminReply =
    AdminReply(status, location, ByteVector.view(body.getBytes(StandardCharsets.UTF_8)))
}
