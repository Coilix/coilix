package dev.coilix.web

import dev.coilix.security.AuthenticationError
import dev.coilix.security.Credentials

/**
 * Reads the [[dev.coilix.security.Credentials]] of a request for the [[dev.coilix.security.Authenticator]].
 *
 * The default, [[dev.coilix.web.BearerCredentialsReader]], reads a bearer token from the `Authorization` header. An
 * application with other credentials, such as a key of a service in its own header or a session cookie, gives its own bean
 * of this type and an authenticator that accepts its credentials:
 *
 * ```scala
 * @Component
 * final class ServiceKeys extends CredentialsReader {
 *   override def read(request: HttpRequest): Either[AuthenticationError, Option[Credentials]] =
 *     request.header("x-service-key").map(ServiceKey(_)) match {
 *       case Some(key) => Right(Some(key))
 *       case None      => BearerCredentialsReader().read(request)
 *     }
 * }
 * ```
 */
trait CredentialsReader {

  /**
   * The credentials of the request.
   *
   * @return
   *   the credentials, none for a request without credentials, which only public endpoints serve, or `InvalidCredentials`
   *   for credentials the reader refuses, answered with `401`
   */
  def read(request: HttpRequest): Either[AuthenticationError, Option[Credentials]]
}
