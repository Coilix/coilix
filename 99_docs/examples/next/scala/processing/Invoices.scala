package com.example
package processing

import dev.coilix.annotation.Component
import java.util.concurrent.atomic.AtomicReference

@Component
final class Invoices {
  private val exported = AtomicReference(Set.empty[String])

  def shops: List[String] = List("acme", "globex", "initech", "umbrella", "hooli")

  def send(shop: String): Unit = exported.getAndUpdate(_ + shop): Unit

  def exportedShops: Set[String] = exported.get
}
