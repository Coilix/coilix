package com.example
package cqrs

import dev.coilix.annotation.Registered
import dev.coilix.common.validation.Violation
import dev.coilix.cqrs.CommandFailure
import dev.coilix.cqrs.CommandType
import dev.coilix.cqrs.CreateCommand
import dev.coilix.cqrs.StateOutcome

case class AddBook(isbn: String, title: String) extends CreateCommand[String, Book, Book, StateOutcome, CommandFailure, Reader] {

  override def key(using Reader) = isbn

  override def violations: List[Violation] =
    if (title.isBlank) List(LibraryMessages.noTitle) else Nil

  override def create(using Reader) = StateOutcome.set(Book(isbn, title, None))
}

@Registered
object AddBook extends CommandType[AddBook, Book]
