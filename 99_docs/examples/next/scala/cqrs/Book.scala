package com.example
package cqrs

case class Book(isbn: String, title: String, borrower: Option[String])
