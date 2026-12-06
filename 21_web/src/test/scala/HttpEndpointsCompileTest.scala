package dev.coilix.web

import dev.coilix.common.EitherIO
import munit.FunSuite

final class HttpEndpointsCompileTest extends FunSuite {

  test("refuses a parameter type without a decoder") {
    val errors = compileErrors(
      """
      import cats.effect.IO
      case class Plate(value: String)
      @HttpApi("/plates")
      trait PlateApi derives HttpEndpoints {
        @Get("/{plate}")
        def find(@Path plate: Plate): IO[String]
      }
      """
    )
    assert(errors.contains("PlateApi.find needs a given dev.coilix.web.ParamDecoder"), errors)
  }

  test("refuses path variables that do not match the @Path parameters") {
    val errors = compileErrors(
      """
      import cats.effect.IO
      @HttpApi("/plates")
      trait PlateApi derives HttpEndpoints {
        @Get("/{plate}")
        def find(@Path number: String): IO[String]
      }
      """
    )
    assert(errors.contains("The path variables of PlateApi.find (plate) do not match its @Path parameters (number)"), errors)
  }

  test("refuses a route served twice") {
    val errors = compileErrors(
      """
      import cats.effect.IO
      @HttpApi("/plates")
      trait PlateApi derives HttpEndpoints {
        @Get("") def list(): IO[String]
        @Get("") def all(): IO[String]
      }
      """
    )
    assert(errors.contains("PlateApi serves a route more than once: GET /plates (list, all)"), errors)
  }

  test("refuses errors that nothing answers") {
    val errors = compileErrors(
      """
      import cats.data.EitherT
      import cats.effect.IO
      @HttpApi("/plates")
      trait PlateApi derives HttpEndpoints {
        @Get("") def list(): EitherIO[String, Response[String]]
      }
      """
    )
    assert(errors.contains("PlateApi.list returns errors of type java.lang.String that nothing answers"), errors)
  }

  test("refuses a parameter without a source and a result that is not an effect") {
    val missing = compileErrors(
      """
      import cats.effect.IO
      @HttpApi("/plates")
      trait PlateApi derives HttpEndpoints {
        @Get("") def list(limit: Int): IO[String]
      }
      """
    )
    val plain   = compileErrors(
      """
      @HttpApi("/plates")
      trait PlateApi derives HttpEndpoints {
        @Get("") def list(): String
      }
      """
    )
    assert(missing.contains("Parameter limit of PlateApi.list needs @Path, @Query, @Header, @Body or @Context"), missing)
    assert(plain.contains("PlateApi.list must return EitherIO[E, Response[A]], IO[Response[A]], IO[A] or IO[Unit]"), plain)
  }

  test("refuses a user of the application that is not a SecuredUser, and users of several types") {
    val plain   = compileErrors(
      """
      import cats.effect.IO
      case class Visitor(name: String)
      @HttpApi("/visits")
      trait VisitApi derives HttpEndpoints {
        @Get("") def list(@Context visitor: Visitor): IO[String]
      }
      """
    )
    val several = compileErrors(
      """
      import cats.effect.IO
      import dev.coilix.security.Role
      import dev.coilix.security.SecuredUser
      case class Clerk(roles: Set[Role]) extends SecuredUser
      case class Auditor(roles: Set[Role]) extends SecuredUser
      @HttpApi("/visits")
      trait VisitApi derives HttpEndpoints {
        @Get("") def list(@Context clerk: Clerk, @Context auditor: Option[Auditor]): IO[String]
      }
      """
    )
    assert(
      plain.contains(
        "VisitApi.list takes Visitor with @Context, which decides its access rule, so Visitor must extend SecuredUser"
      ),
      plain
    )
    assert(several.contains("VisitApi.list takes users of several types (Clerk, Auditor) with @Context"), several)
  }
}
