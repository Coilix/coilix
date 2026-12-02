package dev.coilix.keycloak.admin

import munit.FunSuite

final class KeycloakErrorTest extends FunSuite {

  private val getUser = AdminOperation(AdminMethod.Get, "/admin/realms/{realm}/users/{user-id}")

  private val exists = KeycloakProblem(Some("User exists with same username"))

  private val all: List[KeycloakError] = List(
    KeycloakError.Unreachable(getUser, "ConnectException: Connection refused"),
    KeycloakError.Rejected(getUser, "the value '..' of realm cannot be sent as one path segment"),
    KeycloakError.SignInRefused("main", 401, KeycloakProblem(Some("Invalid client credentials"), Some("unauthorized_client"))),
    KeycloakError.Unauthorized(getUser, KeycloakProblem()),
    KeycloakError.Forbidden(getUser, KeycloakProblem(error = Some("unknown_error"))),
    KeycloakError.NotFound(getUser, KeycloakProblem(error = Some("User not found"))),
    KeycloakError.Conflict(getUser, exists),
    KeycloakError.Invalid(getUser, KeycloakProblem(fields = List(FieldProblem("email", "invalidEmailMessage")))),
    KeycloakError.ServerFailure(getUser, 502, KeycloakProblem()),
    KeycloakError.UnexpectedStatus(getUser, 418, KeycloakProblem()),
    KeycloakError.Unreadable(getUser, "Missing required field at .id"),
    KeycloakError.CreatedWithoutId(AdminOperation(AdminMethod.Post, "/admin/realms/{realm}/users"), None)
  )

  test("gives every case its own message code under keycloak") {
    assertEquals(all.map(_.code).distinct.size, all.size)
    assert(all.forall(_.code.startsWith("keycloak.")), all.map(_.code).toString)
  }

  test("names the operation and the status in the arguments of answered calls, with what Keycloak said") {
    assertEquals(
      KeycloakError.Conflict(getUser, exists).arguments,
      Map(
        "operation" -> "GET /admin/realms/{realm}/users/{user-id}",
        "status"    -> "409",
        "reason"    -> "User exists with same username"
      )
    )
    assertEquals(
      KeycloakError.Invalid(
        getUser,
        KeycloakProblem(fields = List(FieldProblem("email", "invalidEmailMessage")))
      ).arguments("reason"),
      "status 400 (email: invalidEmailMessage)"
    )
    assertEquals(KeycloakError.ServerFailure(getUser, 502, KeycloakProblem()).arguments("status"), "502")
  }

  test("gives the errors without an HTTP answer the arguments their messages need") {
    assertEquals(
      KeycloakError.Unreachable(getUser, "timeout").arguments,
      Map("operation" -> "GET /admin/realms/{realm}/users/{user-id}", "reason" -> "timeout")
    )
    assertEquals(KeycloakError.Rejected(getUser, "bad value").arguments("reason"), "bad value")
    assertEquals(
      KeycloakError.SignInRefused("main", 400, KeycloakProblem(error = Some("invalid_grant"))).arguments,
      Map("client" -> "main", "status" -> "400", "reason" -> "invalid_grant")
    )
    assertEquals(KeycloakError.Unreadable(getUser, "no id").arguments("reason"), "no id")
    assertEquals(
      KeycloakError.CreatedWithoutId(getUser, Some("http://kc/admin/realms/shop/users/")).arguments("location"),
      "http://kc/admin/realms/shop/users/"
    )
    assertEquals(KeycloakError.CreatedWithoutId(getUser, None).arguments("location"), "none")
  }

  test("writes a message for logs that names the operation instead of the path") {
    assertEquals(
      KeycloakError.NotFound(getUser, KeycloakProblem(error = Some("User not found"))).message,
      "Keycloak answered GET /admin/realms/{realm}/users/{user-id} with 404: User not found"
    )
    assertEquals(
      KeycloakError.SignInRefused("main", 401, KeycloakProblem(Some("Invalid client credentials"))).message,
      "Keycloak refused to sign in client main (401): Invalid client credentials"
    )
    assertEquals(
      KeycloakError.CreatedWithoutId(AdminOperation(AdminMethod.Post, "/admin/realms/{realm}/users"), None).message,
      "Keycloak created the resource of POST /admin/realms/{realm}/users but its id cannot be read from Location (none)"
    )
    assertEquals(
      KeycloakError.Unreachable(getUser, "timeout").message,
      "Keycloak did not answer GET /admin/realms/{realm}/users/{user-id}: timeout"
    )
    assertEquals(
      KeycloakError.Rejected(getUser, "bad value").message,
      "GET /admin/realms/{realm}/users/{user-id} was not sent: bad value"
    )
    assertEquals(
      KeycloakError.Unreadable(getUser, "Missing required field at .id").message,
      "The answer to GET /admin/realms/{realm}/users/{user-id} cannot be read: Missing required field at .id"
    )
  }

  test("calls only failures of the server or the network retryable") {
    assertEquals(all.filter(_.retryable).map(_.code), List("keycloak.unreachable", "keycloak.server-failure"))
  }

  test("raises the error as an exception with its message, keeping the error") {
    val error     = KeycloakError.Conflict(getUser, exists)
    val exception = error.exception
    assertEquals((exception.error, exception.getMessage), (error, error.message))
  }
}
