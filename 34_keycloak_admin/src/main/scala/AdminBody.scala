package dev.coilix.keycloak.admin

import io.circe.Json

/** The body of an Admin API request. */
enum AdminBody {

  /** A JSON document, sent without its `null` fields so that Keycloak keeps what the request does not set. */
  case Document(json: Json)

  /** Plain text, such as the label of a credential. */
  case Text(text: String)
}
