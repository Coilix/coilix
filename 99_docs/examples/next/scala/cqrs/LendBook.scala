package com.example
package cqrs

import dev.coilix.annotation.Registered
import dev.coilix.cqrs.CommandFailure
import dev.coilix.cqrs.CommandType
import dev.coilix.cqrs.StateOutcome
import dev.coilix.cqrs.UpdateCommand

case class LendBook(isbn: String) extends UpdateCommand[String, Book, Book, StateOutcome, CommandFailure, Reader] {

  override def key(using Reader) = isbn

  override def update(book: Book)(using reader: Reader) =
    if (book.borrower.isDefined) fail(CommandFailure.Rejected(LibraryMessages.lent.message))
    else StateOutcome.set(book.copy(borrower = reader.member))
}

@Registered
object LendBook extends CommandType[LendBook, Book]
