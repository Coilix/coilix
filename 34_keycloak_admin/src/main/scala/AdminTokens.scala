package dev.coilix.keycloak.admin

import cats.data.EitherT
import cats.effect.IO

/** The access tokens of one Admin API client. */
trait AdminTokens {

  /** A token that can be sent now, signing in or refreshing when the kept one is about to expire. */
  def current: EitherT[IO, KeycloakError, String]

  /**
   * Forgets `access` after Keycloak answered it with `401`, so the next [[current]] obtains a new one. A token already replaced
   * by another call is left alone, so concurrent rejections cause one new token.
   */
  def reject(access: String): IO[Unit]
}
