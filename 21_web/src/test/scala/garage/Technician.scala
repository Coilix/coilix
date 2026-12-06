package dev.coilix.web
package garage

/** The user of the garage application, made from the principal by [[dev.coilix.web.garage.Technicians]]. */
case class Technician(name: String, senior: Boolean, bay: Option[String])
