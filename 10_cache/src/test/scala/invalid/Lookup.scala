package dev.coilix.cache
package invalid

import cats.effect.IO

trait Lookup {
  def value(key: String): IO[String]

  def plain(key: String): String
}
