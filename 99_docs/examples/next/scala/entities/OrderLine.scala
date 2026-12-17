package com.example
package entities

import dev.coilix.json.JsonObject

case class OrderLine(product: String, quantity: Int, price: BigDecimal) derives JsonObject
