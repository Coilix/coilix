package dev.coilix.web
package garage

import dev.coilix.annotation.Component
import dev.coilix.security.AuthenticationError
import dev.coilix.security.Credentials

/** Reads the key of a bay from `X-Garage-Key`, and a bearer token otherwise. */
@Component
final class GarageKeys extends CredentialsReader {
  override def read(request: HttpRequest): Either[AuthenticationError, Option[Credentials]] =
    request.header("x-garage-key").fold(BearerCredentialsReader().read(request))(key => Right(Some(GarageKey(key))))
}
