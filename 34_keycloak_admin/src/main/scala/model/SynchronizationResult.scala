package dev.coilix.keycloak.admin
package model

import dev.coilix.json.DecoderObject

/**
 * The outcome of a synchronization of a user federation or its mappers.
 *
 * @param ignored
 *   whether Keycloak skipped it, for example because another one was running
 * @param status
 *   the summary of Keycloak, such as `2 imported users, 0 updated users`
 */
case class SynchronizationResult(
  ignored: Boolean        = false,
  added:   Int            = 0,
  updated: Int            = 0,
  removed: Int            = 0,
  failed:  Int            = 0,
  status:  Option[String] = None
) derives DecoderObject
