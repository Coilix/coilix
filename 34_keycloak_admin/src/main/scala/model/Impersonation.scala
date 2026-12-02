package dev.coilix.keycloak.admin
package model

import dev.coilix.json.DecoderObject

/**
 * The outcome of impersonating a user: the admin's browser session now acts as that user.
 *
 * @param redirect
 *   where the admin console sends the browser, such as the account console of the user's realm
 * @param sameRealm
 *   whether the user is in the realm of the admin
 */
case class Impersonation(redirect: Option[String] = None, sameRealm: Boolean = false) derives DecoderObject
