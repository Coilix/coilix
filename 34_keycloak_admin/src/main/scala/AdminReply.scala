package dev.coilix.keycloak.admin

/**
 * An answer of the Admin API, read whole. The read function of a request gets only successful ones.
 *
 * @param status
 *   the HTTP status
 * @param location
 *   the `Location` header of a created resource
 * @param body
 *   the body as text
 */
case class AdminReply(status: Int, location: Option[String], body: String)
