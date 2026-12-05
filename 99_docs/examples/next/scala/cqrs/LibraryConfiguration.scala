package com.example
package cqrs

import cats.effect.IO
import cats.effect.Ref
import dev.coilix.annotation.Bean
import dev.coilix.annotation.Configuration
import dev.coilix.cqrs.CommandContextFactory
import dev.coilix.cqrs.CommandContexts
import dev.coilix.cqrs.CommandFailure
import dev.coilix.cqrs.CommandLine
import dev.coilix.cqrs.Loaded
import dev.coilix.cqrs.StateOutcome

@Configuration
final class LibraryConfiguration {

  @Bean
  def shelf: IO[Shelf] = Ref.of[IO, Map[String, Loaded[Book]]](Map.empty).map(Shelf(_))

  @Bean
  def bookLine(shelf: Shelf): CommandLine[String, Book, StateOutcome, CommandFailure, Unit, Reader] =
    CommandLine(shelf, shelf, CommandContextFactory.pure(origin => CommandContexts((), Reader(origin.principal.map(_.id)))))
}
