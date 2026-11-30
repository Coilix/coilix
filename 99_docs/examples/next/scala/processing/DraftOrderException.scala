package com.example
package processing

final class DraftOrderException(order: String) extends RuntimeException(s"$order is a draft")
