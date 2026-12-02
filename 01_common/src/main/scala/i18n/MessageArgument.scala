package dev.coilix.common
package i18n

/**
 * One value of a [[dev.coilix.common.i18n.MessageTemplate]] or [[dev.coilix.common.validation.ViolationTemplate]]: the name
 * of its placeholder and how it is read from the input.
 *
 * @param name
 *   the name of the placeholder, taken from the field the function reads, such as `email` for `_.email`, or its position
 *   such as `0` for a function that reads no field
 */
case class MessageArgument[T](name: String, value: T => String)
