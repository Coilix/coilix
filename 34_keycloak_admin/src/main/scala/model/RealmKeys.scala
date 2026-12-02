package dev.coilix.keycloak.admin
package model

import dev.coilix.json.DecoderObject

/**
 * The keys of a realm (`KeysMetadataRepresentation`).
 *
 * @param active
 *   the id of the active key of each algorithm, such as `RS256`
 */
case class RealmKeys(active: Map[String, String] = Map.empty, keys: List[RealmKey] = Nil) derives DecoderObject
