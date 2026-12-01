package com.example
package cache

import cats.effect.IO

trait Bank {
  def rate(currency: String): IO[BigDecimal]
}
