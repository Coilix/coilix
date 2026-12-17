package dev.coilix.events
package listeners

import cats.effect.IO
import dev.coilix.annotation.Component
import dev.coilix.annotation.EventListener
import dev.coilix.events.model.Changed
import dev.coilix.events.model.Person

@Component
final class PersonWatcher {
  val changes: Recorder[Changed[Person]] = Recorder()

  @EventListener
  def onPersonChanged(event: Changed[Person]): IO[Unit] = IO(changes.record(event))
}
