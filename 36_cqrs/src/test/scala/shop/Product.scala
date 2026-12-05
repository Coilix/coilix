package dev.coilix.cqrs
package shop

case class Product(id: String, name: String, price: Int) extends Record
