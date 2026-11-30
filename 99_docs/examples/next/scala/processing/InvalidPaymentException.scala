package com.example
package processing

final class InvalidPaymentException(payment: String) extends RuntimeException(s"$payment has a negative amount")
