package dev.coilix.graphql

import cats.effect.IO
import dev.coilix.graphql.workshop.Colour
import dev.coilix.graphql.workshop.Fuel
import dev.coilix.graphql.workshop.Garage
import dev.coilix.graphql.workshop.Mechanic
import dev.coilix.graphql.workshop.Owner
import dev.coilix.graphql.workshop.Plate
import dev.coilix.graphql.workshop.Team
import dev.coilix.graphql.workshop.Vin
import dev.coilix.graphql.workshop.Visit
import io.circe.Json
import munit.CatsEffectSuite
import sangria.execution.Executor
import sangria.marshalling.circe.CirceResultMarshaller
import sangria.parser.QueryParser
import sangria.schema.Field
import sangria.schema.ObjectType
import sangria.schema.Schema
import sangria.schema.fields
import scala.concurrent.ExecutionContext

class GraphQLContextTest extends CatsEffectSuite {

  private def visit(fuel: Fuel) =
    Visit(Vin("WVWZZZ1KZ6W000001"), Plate("KR 1"), fuel, Colour.Red, None, Nil, 1L, BigDecimal(1))

  private val garage = Garage(List(visit(Fuel.Diesel), visit(Fuel.Diesel), visit(Fuel.Electric)))

  private val team = Team(Mechanic("Ann", Fuel.Diesel), List(Mechanic("Bob", Fuel.Electric)), Some(Owner("Eve", None)))

  private val query = ObjectType(
    "Query",
    fields[Garage, Unit](Field("team", summon[sangria.schema.ObjectLikeType[Garage, Team]], resolve = _ => team))
  )

  private val schema = Schema(query)

  test("fields of a context object read the context of the query, also in nested context objects") {
    run("{ team { lead { name visits } members { name visits } owner { name } } }").map(result =>
      assertEquals(
        result.noSpaces,
        """{"data":{"team":{"lead":{"name":"Ann","visits":2},"members":[{"name":"Bob","visits":1}],"owner":{"name":"Eve"}}}}"""
      )
    )
  }

  private def run(document: String): IO[Json] =
    IO.fromTry(QueryParser.parse(document))
      .flatMap(parsed =>
        IO.fromFuture(IO(Executor.execute(schema, parsed, garage)(using ExecutionContext.global, CirceResultMarshaller)))
      )
}
