package com.example
package cqrs

import cats.data.EitherT
import cats.effect.IO
import cats.effect.Ref
import dev.coilix.common.EitherIO
import dev.coilix.cqrs.Change
import dev.coilix.cqrs.CommandFailure
import dev.coilix.cqrs.Loaded
import dev.coilix.cqrs.StateLoader
import dev.coilix.cqrs.StateOutcome
import dev.coilix.cqrs.StateWriter
import dev.coilix.cqrs.Version
import dev.coilix.cqrs.WriteFailure

case class Shelf(books: Ref[IO, Map[String, Loaded[Book]]])
    extends StateLoader[String, Book, CommandFailure] with StateWriter[String, Book, StateOutcome, CommandFailure] {

  override def load(isbn: String): EitherIO[CommandFailure, Option[Loaded[Book]]] =
    EitherT.liftF(books.get.map(_.get(isbn)))

  override def write(
    isbn:     String,
    change:   Change[Book],
    outcome:  StateOutcome[Book],
    expected: Option[Version]
  ): EitherIO[WriteFailure[CommandFailure], Unit] =
    EitherT(books.modify { current =>
      if (current.get(isbn).flatMap(_.version) != expected) (current, Left(WriteFailure.Conflict))
      else (saved(current, isbn, change.after, expected), Right(()))
    })

  private def saved(current: Map[String, Loaded[Book]], isbn: String, after: Option[Book], expected: Option[Version]) =
    after.fold(current - isbn)(book =>
      current.updated(isbn, Loaded(book, Some(Version(expected.fold(1)(_.value.toInt + 1).toString))))
    )
}
