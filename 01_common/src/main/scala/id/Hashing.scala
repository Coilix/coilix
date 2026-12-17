package dev.coilix.common
package id

import java.security.MessageDigest
import java.util.zip.CRC32

/** The hashes used by identifiers. */
private[id] object Hashing {

  /** The SHA-256 of `bytes`. */
  def sha256(bytes: Array[Byte]): Array[Byte] =
    MessageDigest.getInstance("SHA-256").digest(bytes)

  /** The CRC-32 of the text, as an unsigned number. */
  def crc32(text: String): Long = {
    val checksum = CRC32()
    checksum.update(text.getBytes(java.nio.charset.StandardCharsets.US_ASCII))
    checksum.getValue
  }
}
