package dev.coilix.cqrs
package shop

case class Cart(id: String, items: List[String]) extends Record
