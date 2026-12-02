package dev.coilix.keycloak.admin

import munit.FunSuite

final class AdminRequestTest extends FunSuite {

  private val users = AdminPath.realm("shop") / "users"

  private def reply(body: String, location: Option[String] = None): AdminReply = AdminReply(200, location, body)

  test("reads an empty body as null, so an optional answer is None") {
    val request = AdminRequest.read[Option[Int]](AdminMethod.Get, users / "count")
    assertEquals(request.read(request.operation, reply("")), Right(None))
  }

  test("reports a body that is not JSON without repeating it") {
    val request = AdminRequest.read[Int](AdminMethod.Get, users / "count")
    assertEquals(
      request.read(request.operation, reply("<html>token=abc</html>")),
      Left(KeycloakError.Unreadable(request.operation, "the body is not JSON"))
    )
  }

  test(
    "reads the id of a created resource from the last segment of Location, also with a trailing slash, and refuses a Location of the collection itself"
  ) {
    val request = AdminRequest.create(users, identity)
    assertEquals(request.read(request.operation, reply("", Some("http://kc/admin/realms/shop/users/abc/"))), Right("abc"))
    assertEquals(
      request.read(request.operation, reply("", Some("http://kc/admin/realms/shop/users/"))).left.map(_.code),
      Left("coilix.keycloak.created.without.id")
    )
  }

  test("adds only the query parameters that have a value, in order") {
    val request =
      AdminRequest.run(AdminMethod.Get, users).withQuery("a" -> Some("1"), "b" -> None).search(None).brief(false).paged(Page(max =
        Some(5)
      ))
    assertEquals(request.query, List("a" -> "1", "briefRepresentation" -> "false", "max" -> "5"))
  }

  test("names the operation by the method and the template of the path") {
    val path = AdminPath.realm("shop") / "users" / ("user-id" -> "ann/1")
    assertEquals(AdminRequest.run(AdminMethod.Delete, path).operation.toString, "DELETE /admin/realms/{realm}/users/{user-id}")
    assertEquals(path.unsendable, None)
    assertEquals((AdminPath.realm("shop") / ("user-id" -> ".")).unsendable, Some("user-id" -> "."))
  }

  test("refuses an empty id before it can reach a path") {
    val failure = intercept[IllegalArgumentException](model.UserId(""))
    assertEquals(failure.getMessage, "requirement failed: UserId cannot be empty")
  }
}
