package dev.coilix.demo
package workshop

import dev.coilix.graphql.ContextObject

/** The GraphQL types of the workshop that read the [[dev.coilix.demo.workshop.ServiceShift]] of the query. */
trait ShiftObject[A] extends ContextObject[A, ServiceShift]
