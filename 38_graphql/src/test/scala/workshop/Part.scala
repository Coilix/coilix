package dev.coilix.graphql
package workshop

case class Part(name: String, parts: List[Part]) derives OutputObject
