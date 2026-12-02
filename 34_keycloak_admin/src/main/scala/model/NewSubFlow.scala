package dev.coilix.keycloak.admin
package model

import dev.coilix.json.EncoderObject

/**
 * A subflow to add to a flow.
 *
 * @param type
 *   `basic-flow`, or `form-flow` for a form
 * @param provider
 *   the form of a `form-flow`, such as `registration-page-form`
 */
case class NewSubFlow(
  alias:       String,
  `type`:      FlowType       = FlowType.Basic,
  provider:    Option[String] = None,
  description: Option[String] = None
) derives EncoderObject
