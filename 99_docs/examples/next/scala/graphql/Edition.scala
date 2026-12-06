package com.example
package graphql

import dev.coilix.graphql.InputObject
import dev.coilix.graphql.OutputObject

sealed trait Edition derives InputObject, OutputObject

object Edition {
  final case class Print(pages: Int) extends Edition

  final case class Ebook(megabytes: Double) extends Edition
}
