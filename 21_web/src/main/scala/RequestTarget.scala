package dev.coilix.web

/**
 * The method and path of a request that no endpoint answers, the input of messages in [[dev.coilix.web.WebMessages]].
 *
 * @param method
 *   the name of the HTTP method
 * @param path
 *   the path of the request
 */
case class RequestTarget(method: String, path: String)
