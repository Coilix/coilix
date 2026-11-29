package dev.coilix.context
package lifecycle

import cats.effect.IO
import dev.coilix.annotation.PreDestroy
import dev.coilix.common.ServiceLifecycle

final class Turnstile extends ServiceLifecycle {

  @PreDestroy
  def lock(): Unit = ()

  override def stop: IO[Unit] = IO.unit
}
