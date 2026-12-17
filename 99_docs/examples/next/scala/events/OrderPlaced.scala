package com.example
package events

final case class OrderPlaced(orderId: String, placedBy: String, total: BigDecimal)
