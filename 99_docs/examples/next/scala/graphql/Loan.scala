package com.example
package graphql

import dev.coilix.graphql.ContextObject
import sangria.macros.derive.AddFields
import sangria.schema.Field
import sangria.schema.OptionType
import sangria.schema.StringType

final case class Loan(bookId: BookId, reader: String)

object Loan extends LibraryObject[Loan] {
  override lazy val objectType = ContextObject.derived(
    AddFields(
      Field(
        "title",
        OptionType(StringType),
        resolve = context => context.ctx.shelf.books.find(_.id == context.value.bookId).map(_.title)
      )
    )
  )
}
