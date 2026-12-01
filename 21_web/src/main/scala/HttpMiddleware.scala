package dev.coilix.web

import cats.effect.IO
import org.http4s.HttpApp

/**
 * A bean that wraps the http4s application of the endpoints, in the order of `@Order`, for what [[dev.coilix.web.HttpFilter]]
 * cannot do, such as compression with a middleware of http4s:
 *
 * ```scala
 * @Component
 * case class Compression() extends HttpMiddleware {
 *   override def wrap(app: HttpApp[IO]): HttpApp[IO] = GZip(app)
 * }
 * ```
 */
trait HttpMiddleware {

  /** The application wrapped by this middleware. */
  def wrap(app: HttpApp[IO]): HttpApp[IO]
}
