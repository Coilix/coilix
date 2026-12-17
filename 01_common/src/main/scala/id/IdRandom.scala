package dev.coilix.common
package id

import cats.effect.IO
import java.security.SecureRandom

/** The random bits of identifiers, from one `SecureRandom`, which is safe to share between threads. */
private[id] object IdRandom {

  private val random = SecureRandom()

  /** `count` random bytes. */
  def bytes(count: Int): IO[Array[Byte]] =
    IO {
      val bytes = new Array[Byte](count)
      random.nextBytes(bytes)
      bytes
    }
}
