package dev.coilix.elasticsearch

import dev.coilix.config.valuetype.Secret

/**
 * The credentials of a cluster: an API key, or a user and a password, or none.
 *
 * @param apiKey
 *   the encoded API key, sent as `Authorization: ApiKey`; it wins over the user and password
 */
case class ElasticsearchAuthSettings(
  username: Option[String] = None,
  password: Option[Secret] = None,
  apiKey:   Option[Secret] = None
)
