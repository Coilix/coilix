package dev.coilix.keycloak.admin

import scodec.bits.ByteVector

/**
 * A file sent in a multipart body, such as a key store or a certificate to upload.
 *
 * @param field
 *   the name of the form field
 * @param name
 *   the file name Keycloak sees
 */
case class AdminFile(field: String, name: String, content: ByteVector)
