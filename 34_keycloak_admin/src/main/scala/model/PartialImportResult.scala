package dev.coilix.keycloak.admin
package model

import dev.coilix.json.DecoderObject

/** The outcome of a partial import: the counts and what happened to each resource. */
case class PartialImportResult(
  added:       Int                    = 0,
  skipped:     Int                    = 0,
  overwritten: Int                    = 0,
  results:     List[ImportedResource] = Nil
) derives DecoderObject
