package com.example
package graphql

import dev.coilix.graphql.InputObject
import dev.coilix.graphql.OutputObject
import sangria.schema.Argument
import sangria.schema.Context
import sangria.schema.Field
import sangria.schema.ListType
import sangria.schema.ObjectType
import sangria.schema.Schema
import sangria.schema.fields

object LibrarySchema {

  private val book = Argument("book", summon[InputObject[Book]].graphqlType)

  private val change = Argument("change", summon[InputObject[BookChange]].graphqlType)

  private val query = ObjectType(
    "Query",
    fields[Library, Unit](
      Field("shelf", summon[OutputObject[Shelf]].graphqlType, resolve = _.ctx.shelf),
      Field("loans", ListType(Loan.objectType), resolve               = _.ctx.loans),
      Field(
        "preview",
        summon[OutputObject[Book]].graphqlType,
        arguments                                                     = List(book, change),
        resolve                                                       = context => previewed(context)
      )
    )
  )

  val schema: Schema[Library, Unit] = Schema(query)

  private def previewed(context: Context[Library, Unit]): Book =
    context.arg[BookChange](change).applyTo(context.arg[Book](book))
}
