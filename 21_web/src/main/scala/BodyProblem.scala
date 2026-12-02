package dev.coilix.web

/**
 * A body of a request that cannot be read, the input of messages in [[dev.coilix.web.WebMessages]].
 *
 * @param reason
 *   why the body cannot be read
 */
case class BodyProblem(reason: String)
