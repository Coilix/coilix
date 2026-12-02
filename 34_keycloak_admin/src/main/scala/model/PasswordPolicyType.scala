package dev.coilix.keycloak.admin
package model

import dev.coilix.json.DecoderObject

/**
 * A rule a password policy can use, such as `length` or `notUsername`.
 *
 * @param configType
 *   the kind of value the rule takes, such as `int`
 */
case class PasswordPolicyType(
  id:                String,
  displayName:       Option[String] = None,
  configType:        Option[String] = None,
  defaultValue:      Option[String] = None,
  multipleSupported: Boolean        = false
) derives DecoderObject
