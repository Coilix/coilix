package dev.coilix.json
package fleet

case class Receipt(vin: Vin, total: BigDecimal) derives EncoderObject
