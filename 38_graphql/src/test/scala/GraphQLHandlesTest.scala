package dev.coilix.graphql

import cats.effect.IO
import dev.coilix.common.edit.EditOption
import dev.coilix.graphql.workshop.Colour
import dev.coilix.graphql.workshop.Drive
import dev.coilix.graphql.workshop.Fuel
import dev.coilix.graphql.workshop.Owner
import dev.coilix.graphql.workshop.Part
import dev.coilix.graphql.workshop.Plate
import dev.coilix.graphql.workshop.Summary
import dev.coilix.graphql.workshop.Vin
import dev.coilix.graphql.workshop.Visit
import dev.coilix.graphql.workshop.VisitChange
import io.circe.Json
import io.circe.syntax.*
import munit.CatsEffectSuite
import sangria.execution.Executor
import sangria.marshalling.circe.CirceResultMarshaller
import sangria.parser.QueryParser
import sangria.renderer.SchemaRenderer
import sangria.schema.Argument
import sangria.schema.Context
import sangria.schema.Field
import sangria.schema.ListType
import sangria.schema.ObjectType
import sangria.schema.Schema
import sangria.schema.StringType
import sangria.schema.fields
import scala.concurrent.ExecutionContext

class GraphQLHandlesTest extends CatsEffectSuite {

  private val visit = Visit(
    Vin("WVWZZZ1KZ6W000001"),
    Plate("KR 12345"),
    Fuel.Electric,
    Colour.Silver,
    Some(Owner("Ann", None)),
    List("company"),
    12000L,
    BigDecimal("99.50")
  )

  private val visitArgument = Argument("visit", summon[InputObject[Visit]].graphqlType)

  private val changeArgument = Argument("change", summon[InputObject[VisitChange]].graphqlType)

  private val driveArgument = Argument("drive", summon[InputObject[Drive]].graphqlType)

  private val plateArgument = Argument("plate", summon[InputObject[Plate]].graphqlType)

  private val query = ObjectType(
    "Query",
    fields[Unit, Unit](
      Field("visits", ListType(summon[OutputObject[Visit]].graphqlType), resolve = _ => List(visit)),
      Field(
        "echo",
        summon[OutputObject[Visit]].graphqlType,
        arguments                                                                = List(visitArgument),
        resolve                                                                  = context => argument[Visit](context, visitArgument)
      ),
      Field("change", StringType, arguments                                      = List(changeArgument), resolve = context => describe(context.arg(changeArgument))),
      Field(
        "drive",
        summon[OutputObject[Drive]].graphqlType,
        arguments                                                                = List(driveArgument),
        resolve                                                                  = context => argument[Drive](context, driveArgument)
      ),
      Field(
        "plate",
        summon[OutputObject[Plate]].graphqlType,
        arguments                                                                = List(plateArgument),
        resolve                                                                  = context => argument[Plate](context, plateArgument)
      ),
      Field("part", summon[OutputObject[Part]].graphqlType, resolve              = _ => Part("engine", List(Part("piston", Nil)))),
      Field("summary", summon[OutputObject[Summary]].graphqlType, resolve        = _ => Summary(3, "hidden"))
    )
  )

  private val schema = Schema(query)

  test("renders value types as their scalars, enums by their JSON names and sealed types as unions and oneOf inputs") {
    val rendered = SchemaRenderer.renderSchema(schema)
    assert(rendered.contains("vin: String!"), rendered)
    assert(rendered.contains("enum Fuel {\n  Petrol\n  Diesel\n  electric\n}"), rendered)
    assert(rendered.contains("input VisitInput {"), rendered)
    assert(rendered.contains("union Drive = Combustion | Battery"), rendered)
    assert(rendered.contains("input DriveInput @oneOf {\n  Combustion: CombustionInput\n  electric: BatteryInput\n}"), rendered)
    assert(rendered.contains("input StringEdit {"), rendered)
    assert(rendered.contains("fuels: [Fuel!] = [Petrol]"), rendered)
    assert(rendered.contains("\"The visits of a day\"\ntype Summary {\n  visits: Int!\n}"), rendered)
  }

  test("writes the fields of a derived output") {
    run("{ visits { vin plate fuel colour owner { name phone } tags mileage price } }").map(result =>
      assertEquals(
        result,
        Json.obj(
          "data" -> Json.obj(
            "visits" -> Json.arr(
              Json.obj(
                "vin"     -> "WVWZZZ1KZ6W000001".asJson,
                "plate"   -> "KR 12345".asJson,
                "fuel"    -> "electric".asJson,
                "colour"  -> "Silver".asJson,
                "owner"   -> Json.obj("name" -> "Ann".asJson, "phone" -> Json.Null),
                "tags"    -> List("company").asJson,
                "mileage" -> 12000L.asJson,
                "price"   -> BigDecimal("99.50").asJson
              )
            )
          )
        )
      )
    )
  }

  test("reads a derived input through its decoder") {
    val document =
      """{ echo(visit: {vin: "WVWZZZ1KZ6W000001", plate: "KR 12345", fuel: electric, colour: Silver, owner: {name: "Ann"}, tags: ["company"], mileage: 12000, price: 99.50}) { vin owner { name } } }"""
    run(document).map(result =>
      assertEquals(
        result,
        Json.obj("data" ->
          Json.obj("echo" -> Json.obj("vin" -> "WVWZZZ1KZ6W000001".asJson, "owner" -> Json.obj("name" -> "Ann".asJson))))
      )
    )
  }

  test("reads edits: a missing field keeps the value, a null value clears it and a value sets it") {
    run("""{ change(change: {note: {value: null}, vin: {value: "WVWZZZ1KZ6W000001"}, fuels: [Petrol]}) }""").map(result =>
      assertEquals(
        result,
        Json.obj("data" -> Json.obj("change" -> "SetTo(None) SetTo(Some(Vin(WVWZZZ1KZ6W000001))) List(Petrol)".asJson))
      )
    ) >> run("""{ change(change: {fuels: []}) }""").map(result =>
      assertEquals(result, Json.obj("data" -> Json.obj("change" -> "NoEdit NoEdit List()".asJson)))
    )
  }

  test("reads a case of a sealed type by its JSON name and returns it as a member of the union") {
    run("""{ drive(drive: {electric: {range: 420}}) { ... on Battery { range fast } } }""").map(result =>
      assertEquals(result, Json.obj("data" -> Json.obj("drive" -> Json.obj("range" -> 420.asJson, "fast" -> Json.Null))))
    )
  }

  test("rejects a value type that its constructor rejects") {
    rejection("""{ change(change: {vin: {value: "short"}, fuels: []}) }""").map(message =>
      assert(message.contains("VIN must have 17 characters"), message)
    ) >> rejection("""{ plate(plate: "") }""").map(message => assert(message.contains("A plate must not be empty"), message))
  }

  test("derives a type that refers to itself and a type with the settings of Sangria") {
    run("{ part { name parts { name } } summary { visits } }").map(result =>
      assertEquals(
        result,
        Json.obj(
          "data" -> Json.obj(
            "part"    ->
              Json.obj("name" -> "engine".asJson, "parts" -> Json.arr(Json.obj("name" -> "piston".asJson))),
            "summary" -> Json.obj("visits" -> 3.asJson)
          )
        )
      )
    )
  }

  test("gives the JSON codecs of the type with its GraphQL handles") {
    assertEquals(visit.asJson.as[Visit], Right(visit))
  }

  private def argument[T](context: Context[Unit, Unit], argument: Argument[T]): T =
    context.arg(argument)

  private def describe(change: VisitChange): String =
    s"${change.note} ${change.vin} ${change.fuels}"

  private def rejection(document: String): IO[String] =
    run(document).attempt.map(_.fold(_.getMessage, _.noSpaces))

  private def run(document: String): IO[Json] =
    IO.fromTry(QueryParser.parse(document))
      .flatMap(query => IO.fromFuture(IO(Executor.execute(schema, query)(using ExecutionContext.global, CirceResultMarshaller))))
}
