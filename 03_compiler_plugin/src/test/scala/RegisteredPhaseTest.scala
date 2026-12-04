package dev.coilix.compiler

import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import munit.FunSuite
import scala.jdk.CollectionConverters.*

final class RegisteredPhaseTest extends FunSuite {
  private val compiler = SnippetCompiler()

  private val annotation =
    "package dev.coilix.annotation { class Registered(name: String = \"\") extends scala.annotation.StaticAnnotation }\n"

  private def registered(output: Path): Map[String, String] = {
    val directory = output.resolve("META-INF/coilix/registered")
    if (!Files.isDirectory(directory)) Map.empty
    else
      Files.list(directory).iterator().asScala.toList
        .map(file => file.getFileName.toString -> Files.readString(file, StandardCharsets.UTF_8))
        .toMap
  }

  test("writes down each annotated object with its binary name and the given name") {
    val (errors, output) = compiler.compiled(
      s"""$annotation
         |package app {
         |  @dev.coilix.annotation.Registered object Plain
         |  @dev.coilix.annotation.Registered(name = "named") object Named
         |  object Outer { @dev.coilix.annotation.Registered object Inner }
         |  object Unmarked
         |}""".stripMargin
    )
    assertEquals(errors, Nil)
    assertEquals(registered(output), Map("app.Plain$" -> "", "app.Named$" -> "named", "app.Outer$Inner$" -> ""))
  }

  test("refuses the annotation on a class or a trait") {
    val errors = compiler.errors(
      s"""$annotation
         |package app {
         |  @dev.coilix.annotation.Registered class Service
         |  @dev.coilix.annotation.Registered trait Contract
         |}""".stripMargin
    )
    assertEquals(
      errors.toSet,
      Set("@Registered marks objects only, not class Service", "@Registered marks objects only, not trait Contract")
    )
  }

  test("writes nothing without the annotation on the classpath") {
    val (errors, output) = compiler.compiled("package app { object Plain }")
    assertEquals((errors, registered(output)), (Nil, Map.empty))
  }
}
