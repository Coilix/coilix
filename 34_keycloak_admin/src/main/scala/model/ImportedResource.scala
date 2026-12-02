package dev.coilix.keycloak.admin
package model

import dev.coilix.json.DecoderObject

/**
 * One resource of a partial import.
 *
 * @param resourceType
 *   the kind, such as `USER`, `GROUP`, `REALM_ROLE`, `CLIENT` or `IDP`
 */
case class ImportedResource(
  action:       ImportAction,
  resourceType: ImportedResourceType,
  resourceName: String,
  id:           Option[String] = None
) derives DecoderObject
