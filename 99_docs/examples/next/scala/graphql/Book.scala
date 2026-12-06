package com.example
package graphql

import dev.coilix.graphql.InputObject
import dev.coilix.graphql.OutputObject

final case class Book(id: BookId, title: String, genre: Genre, edition: Edition, tags: List[String])
    derives InputObject, OutputObject
