package dev.coilix.security

/**
 * What a request presents to prove who makes it, for the [[dev.coilix.security.Authenticator]].
 *
 * The framework reads a [[dev.coilix.security.BearerToken]] by default. An application with another kind of credentials,
 * such as a key of a service in its own header, declares its own type and reads it from the request, and its authenticator
 * accepts it. The `toString` of credentials must not show their secret, because they reach logs.
 */
trait Credentials
