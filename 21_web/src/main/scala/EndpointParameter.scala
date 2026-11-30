package dev.coilix.web

import scala.quoted.Type

/**
 * One parameter of an endpoint method, as [[dev.coilix.web.HttpEndpointsMacro]] plans it.
 *
 * @param name
 *   the name of the parameter
 * @param source
 *   where its value comes from
 * @param tpe
 *   its type
 */
private[web] case class EndpointParameter(name: String, source: ParameterSource, tpe: Type[?])
