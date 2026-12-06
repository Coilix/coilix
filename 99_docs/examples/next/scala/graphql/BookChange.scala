package com.example
package graphql

import dev.coilix.common.edit.EditOption
import dev.coilix.graphql.InputObject

final case class BookChange(title: EditOption[String] = EditOption.NoEdit, tags: EditOption[List[String]] = EditOption.NoEdit)
    derives InputObject {

  def applyTo(book: Book): Book =
    book.copy(title = title.fold(book.title, book.title)(identity), tags = tags.fold(book.tags, Nil)(identity))
}
