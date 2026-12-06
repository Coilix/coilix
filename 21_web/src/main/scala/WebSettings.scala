package dev.coilix.web

import dev.coilix.config.Environment
import dev.coilix.config.enums.EnumResolver
import scala.concurrent.duration.DurationInt
import scala.concurrent.duration.FiniteDuration

/**
 * The settings under `coilix.web`; lists are written as text separated by commas.
 *
 * ```yaml
 * coilix.web:
 *   port: 8080
 *   management: { port: 8081 }
 *   cors.allowed-origins: https://fleet.example.com
 *   disabled-endpoints: VehicleApi.remove
 * ```
 *
 * @param enabled
 *   whether the server of the endpoints starts
 * @param host
 *   the address the server listens on
 * @param port
 *   the port of the endpoints, `0` for any free port
 * @param managementEnabled
 *   whether the management server with health starts, under `management.enabled`
 * @param managementHost
 *   the address of the management server, under `management.host`
 * @param managementPort
 *   the port of the management server, under `management.port`
 * @param shutdownTimeout
 *   how long closing waits for requests in progress
 * @param drainDelay
 *   how long closing waits with readiness down before it stops taking requests, so a load balancer stops sending them
 * @param maxBodySize
 *   the largest body in bytes, larger ones get `413`
 * @param includeDetails
 *   whether a `500` names the class and message of the failure, under `errors.include-details`, only for development
 * @param corsOrigins
 *   the origins allowed to call from a browser, `*` for any, under `cors.allowed-origins`
 * @param corsMethods
 *   the methods allowed from a browser, under `cors.allowed-methods`
 * @param corsHeaders
 *   the headers allowed from a browser, under `cors.allowed-headers`
 * @param accessLog
 *   whether each request is logged, under `access-log.enabled`
 * @param accessLogHeaders
 *   whether the access log names the headers, under `access-log.headers`, with secret ones masked
 * @param maskedHeaders
 *   headers masked in the access log beside `Authorization`, `Cookie` and `Set-Cookie`, under `access-log.masked-headers`
 * @param disabledEndpoints
 *   endpoints that are not served, as `VehicleApi` for a trait or `VehicleApi.remove` for a method
 */
case class WebSettings(
  enabled:           Boolean          = true,
  host:              String           = "0.0.0.0",
  port:              Int              = 8080,
  managementEnabled: Boolean          = true,
  managementHost:    String           = "0.0.0.0",
  managementPort:    Int              = 8081,
  shutdownTimeout:   FiniteDuration   = 30.seconds,
  drainDelay:        FiniteDuration   = 0.seconds,
  maxBodySize:       Int              = 1024 * 1024,
  includeDetails:    Boolean          = false,
  corsOrigins:       Set[String]      = Set.empty,
  corsMethods:       List[HttpMethod] = List(HttpMethod.Get, HttpMethod.Post, HttpMethod.Put, HttpMethod.Patch, HttpMethod.Delete),
  corsHeaders:       List[String]     = List("Authorization", "Content-Type", "Accept-Language"),
  accessLog:         Boolean          = true,
  accessLogHeaders:  Boolean          = false,
  maskedHeaders:     Set[String]      = Set.empty,
  disabledEndpoints: Set[String]      = Set.empty
) {

  /** Whether the endpoint is disabled by its trait or by its method. */
  def disables(endpoint: Endpoint[?]): Boolean =
    disabledEndpoints.contains(endpoint.api) || disabledEndpoints.contains(s"${endpoint.api}.${endpoint.name}")

  /** The headers whose values the access log masks, in lower case. */
  def secretHeaders: Set[String] = Set("authorization", "cookie", "set-cookie") ++ maskedHeaders.map(_.toLowerCase)
}

/** Reads the web settings. */
object WebSettings {

  /** The section of the settings. */
  val path: String = "coilix.web"

  /** Reads `coilix.web`, with the defaults of Coilix for missing keys. */
  def from(environment: Environment): WebSettings = {
    val defaults = WebSettings()
    def value[A: scala.reflect.ClassTag](key: String, default: A): A                    = environment.get[A](s"$path.$key").getOrElse(default)
    def list(key: String):                                         Option[List[String]] =
      environment.get[String](s"$path.$key").map(_.split(',').toList.map(_.trim).filter(_.nonEmpty))
    WebSettings(
      enabled           = value("enabled", defaults.enabled),
      host              = value("host", defaults.host),
      port              = value("port", defaults.port),
      managementEnabled = value("management.enabled", defaults.managementEnabled),
      managementHost    = value("management.host", defaults.managementHost),
      managementPort    = value("management.port", defaults.managementPort),
      shutdownTimeout   = value("shutdown-timeout", defaults.shutdownTimeout),
      drainDelay        = value("drain-delay", defaults.drainDelay),
      maxBodySize       = value("max-body-size", defaults.maxBodySize),
      includeDetails    = value("errors.include-details", defaults.includeDetails),
      corsOrigins       = list("cors.allowed-origins").fold(defaults.corsOrigins)(_.toSet),
      corsMethods       = list("cors.allowed-methods").fold(defaults.corsMethods)(_.map(EnumResolver.valueOf[HttpMethod])),
      corsHeaders       = list("cors.allowed-headers").getOrElse(defaults.corsHeaders),
      accessLog         = value("access-log.enabled", defaults.accessLog),
      accessLogHeaders  = value("access-log.headers", defaults.accessLogHeaders),
      maskedHeaders     = list("access-log.masked-headers").fold(defaults.maskedHeaders)(_.toSet),
      disabledEndpoints = list("disabled-endpoints").fold(defaults.disabledEndpoints)(_.toSet)
    )
  }
}
