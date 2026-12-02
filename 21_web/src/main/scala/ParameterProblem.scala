package dev.coilix.web

/**
 * A parameter of a request that cannot be read, the input of messages in [[dev.coilix.web.WebMessages]].
 *
 * @param parameter
 *   the name of the parameter
 * @param reason
 *   why its value cannot be read
 */
case class ParameterProblem(parameter: String, reason: String)
