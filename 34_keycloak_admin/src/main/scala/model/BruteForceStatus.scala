package dev.coilix.keycloak.admin
package model

import dev.coilix.json.DecoderObject

/**
 * Whether brute force detection locked a user out.
 *
 * @param numFailures
 *   the failed sign-ins counted
 * @param disabled
 *   whether the user is locked out now
 * @param lastIPFailure
 *   the address of the last failed sign-in
 * @param lastFailure
 *   when the last sign-in failed, in epoch milliseconds
 */
case class BruteForceStatus(
  numFailures:   Int            = 0,
  disabled:      Boolean        = false,
  lastIPFailure: Option[String] = None,
  lastFailure:   Long           = 0L
) derives DecoderObject
