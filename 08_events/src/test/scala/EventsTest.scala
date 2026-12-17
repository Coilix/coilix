package dev.coilix.events

import cats.data.EitherT
import cats.effect.IO
import dev.coilix.common.EitherIO
import dev.coilix.common.GenericType
import dev.coilix.common.TypeInfo
import dev.coilix.events.listeners.Recorder
import dev.coilix.events.model.Changed
import dev.coilix.events.model.Person
import munit.CatsEffectSuite

final class EventsTest extends CatsEffectSuite {

  test("publishes through the publisher in scope with the static type of the event") {
    val published        = Recorder[(Any, GenericType)]()
    given EventPublisher = new EventPublisher {
      override def tryPublish[E: TypeInfo](event: E): EitherIO[PublishError, Unit] =
        EitherT.right(IO(published.record((event, TypeInfo[E].genericType))))
    }
    Events.publish(Changed(Person("Ann"))).map { _ =>
      assertEquals(
        published.recorded,
        List((Changed(Person("Ann")), GenericType.Concrete(classOf[Changed[?]], List(GenericType.of(classOf[Person])))))
      )
    }
  }

  test("tryPublish returns the error of the publisher in scope, and publish fails with its exception") {
    given EventPublisher = new EventPublisher {
      override def tryPublish[E: TypeInfo](event: E): EitherIO[PublishError, Unit] =
        EitherT.leftT(PublishError.Closed(TypeInfo[E].genericType))
    }
    for {
      refused <- Events.tryPublish(Person("Ann")).value
      failure <- Events.publish(Person("Ann")).intercept[EventBusClosedException]
    } yield {
      assertEquals(refused, Left(PublishError.Closed(GenericType.of(classOf[Person]))))
      assertEquals(failure.getMessage, s"Cannot publish an event of type ${classOf[Person].getName}, the context is closed")
    }
  }
}
