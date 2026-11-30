package dev.coilix.web

/**
 * A request that reached an endpoint, with what Coilix found out about it.
 *
 * @param request
 *   the request
 * @param body
 *   the bytes of its body, read before the endpoint
 * @param pathValues
 *   the values of the variables of the path
 * @param context
 *   the context of the request
 * @param beans
 *   the beans the endpoint needs, such as its error converters
 */
case class EndpointCall(
  request:    HttpRequest,
  body:       Array[Byte],
  pathValues: Map[String, String],
  context:    RequestContext,
  beans:      WebBeans
)
