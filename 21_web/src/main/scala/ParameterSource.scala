package dev.coilix.web

/** Where an endpoint parameter comes from, read by [[dev.coilix.web.HttpEndpointsMacro]] from its annotation. */
private[web] enum ParameterSource {

  /** The path variable with the name. */
  case FromPath(name: String)

  /** The query parameter with the name. */
  case FromQuery(name: String)

  /** The header with the name. */
  case FromHeader(name: String)

  /** The body, validated when `valid`. */
  case FromBody(valid: Boolean)

  /** The context of the request. */
  case FromContext
}
