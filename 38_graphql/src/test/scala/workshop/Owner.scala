package dev.coilix.graphql
package workshop

case class Owner(name: String, phone: Option[String]) derives InputObject, OutputObject
