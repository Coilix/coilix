package dev.coilix.web

import scala.quoted.Type

/**
 * One endpoint method of an [[dev.coilix.web.HttpApi]] trait as plain data, read by [[dev.coilix.web.HttpEndpointsMacro]]
 * before it generates code.
 *
 * @param api
 *   the simple name of the trait
 * @param name
 *   the name of the method
 * @param verb
 *   the HTTP method
 * @param prefix
 *   the path of the trait
 * @param path
 *   the path of the method
 * @param withParentheses
 *   whether the method has a parameter list
 * @param parameters
 *   its parameters, in order
 * @param result
 *   its result type
 * @param converters
 *   the error converters of the method, which must convert its errors
 * @param apiConverters
 *   the error converters of the trait, used for the methods whose errors they convert
 */
private[web] case class EndpointPlan(
  api:             String,
  name:            String,
  verb:            HttpMethod,
  prefix:          String,
  path:            String,
  withParentheses: Boolean,
  parameters:      List[EndpointParameter],
  result:          Type[?],
  converters:      List[Type[?]],
  apiConverters:   List[Type[?]]
) {

  /** The method as `VehicleApi.find`, for errors. */
  def where: String = s"$api.$name"
}
