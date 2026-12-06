package com.example
package graphql

import cats.effect.IO
import io.circe.Json
import munit.CatsEffectSuite
import sangria.execution.Executor
import sangria.marshalling.circe.CirceResultMarshaller
import sangria.parser.QueryParser
import sangria.renderer.SchemaRenderer
import scala.concurrent.ExecutionContext

class LibrarySchemaTest extends CatsEffectSuite {

  private val shelf =
    Shelf("Classics", List(Book(BookId("B-1"), "Pan Tadeusz", Genre.Poetry, Edition.Print(340), List("epic"))), "Hall A")

  test("the handles give the types of the schema") {
    val rendered = SchemaRenderer.renderSchema(LibrarySchema.schema)
    assert(rendered.contains("union Edition = Print | Ebook"), rendered)
    assert(rendered.contains("input EditionInput @oneOf {"), rendered)
    assert(rendered.contains("enum Genre {\n  novel\n  poetry\n}"), rendered)
    assert(!rendered.contains("location"), rendered)
  }

  test("a query reads the input through the decoders and returns the output") {
    val document =
      """{ preview(book: {id: "B-2", title: "Lalka", genre: novel, edition: {Ebook: {megabytes: 2.5}}, tags: []}, change: {tags: {value: ["realism"]}}) { id title tags edition { ... on Ebook { megabytes } } } }"""
    run(document).map(result =>
      assertEquals(
        result.noSpaces,
        """{"data":{"preview":{"id":"B-2","title":"Lalka","tags":["realism"],"edition":{"megabytes":2.5}}}}"""
      )
    )
  }

  test("a field of a context object reads the context of the query") {
    run("{ loans { reader title } }").map(result =>
      assertEquals(result.noSpaces, """{"data":{"loans":[{"reader":"Ann","title":"Pan Tadeusz"}]}}""")
    )
  }

  test("a value type rejects an invalid value with the message of its constructor") {
    run(
      """{ preview(book: {id: "2", title: "Lalka", genre: novel, edition: {Print: {pages: 1}}, tags: []}, change: {}) { id } }"""
    ).attempt
      .map(result => assert(result.left.exists(_.getMessage.contains("A book id starts with B-")), result))
  }

  private def run(document: String): IO[Json] =
    IO.fromTry(QueryParser.parse(document))
      .flatMap(query =>
        IO.fromFuture(IO(Executor.execute(LibrarySchema.schema, query, Library(shelf, List(Loan(BookId("B-1"), "Ann"))))(using
          ExecutionContext.global,
          CirceResultMarshaller
        )))
      )
}
