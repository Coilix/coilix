package dev.coilix.graphql
package workshop

import dev.coilix.common.edit.EditOption

case class Booking(note: EditOption[String], workshop: Workshop)
