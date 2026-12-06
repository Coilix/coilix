package dev.coilix.graphql

import munit.FunSuite

class GraphQLCompileErrorsTest extends FunSuite {

  test("rejects a Map, which GraphQL has no type for") {
    assert(compileErrors("OutputObject.derived[dev.coilix.graphql.workshop.Rack]").contains("Rack.slots is a Map"))
  }

  test("rejects a Set in input, which GraphQL reads only as a list") {
    assert(compileErrors("InputObject.derived[dev.coilix.graphql.workshop.Rack]").contains("Rack.sizes is a Set"))
  }

  test("rejects an edit in output") {
    assert(compileErrors("OutputObject.derived[dev.coilix.graphql.workshop.Booking]").contains("Booking.note is an EditOption"))
  }

  test("names the handle that a field of a case class without one needs") {
    val errors = compileErrors("InputObject.derived[dev.coilix.graphql.workshop.Booking]")
    assert(errors.contains("Booking.workshop of type dev.coilix.graphql.workshop.Workshop has no GraphQL input type"), errors)
    assert(errors.contains("derives InputObject"), errors)
  }

  test("rejects a case without fields, which a GraphQL case cannot be") {
    assert(compileErrors("OutputObject.derived[dev.coilix.graphql.workshop.Lift]").contains("The case Lowered"))
  }

  test("rejects input of a sealed type with a discriminator") {
    assert(compileErrors("InputObject.derived[dev.coilix.graphql.workshop.Signal]").contains("has @Discriminator"))
  }

  test("rejects the settings of Sangria on a type that is not a case class") {
    assert(compileErrors("OutputObject.configured[dev.coilix.graphql.workshop.Signal]()").contains("is not a case class"))
  }

  test("rejects a field whose handle reads another context") {
    val errors = compileErrors(
      "ContextObject.derived[dev.coilix.graphql.workshop.Crew, dev.coilix.graphql.workshop.Depot]()"
    )
    assert(errors.contains("Crew.lead of type dev.coilix.graphql.workshop.Mechanic reads the context"), errors)
  }

  test("rejects a field that reads a context in an output without one") {
    assert(compileErrors("OutputObject.derived[dev.coilix.graphql.workshop.Crew]").contains("reads the context"))
  }

  test("derives the object type of a context only for a case class") {
    assert(
      compileErrors("ContextObject.derived[dev.coilix.graphql.workshop.Drive, Unit]()").contains("is not a case class")
    )
  }
}
