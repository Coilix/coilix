package dev.coilix.keycloak.admin

import munit.FunSuite

final class KeycloakProblemTest extends FunSuite {

  test("reads the error message of the Admin API") {
    assertEquals(
      KeycloakProblem.of("""{"errorMessage":"User exists with same username"}"""),
      KeycloakProblem(Some("User exists with same username"))
    )
  }

  test("reads an OAuth error with its description") {
    assertEquals(
      KeycloakProblem.of("""{"error":"invalid_grant","error_description":"Invalid user credentials"}"""),
      KeycloakProblem(Some("Invalid user credentials"), Some("invalid_grant"))
    )
  }

  test("reads one refused field and a list of them, with their parameters") {
    assertEquals(
      KeycloakProblem.of("""{"field":"email","errorMessage":"invalidEmailMessage","params":["email","ann@"]}"""),
      KeycloakProblem(fields = List(FieldProblem("email", "invalidEmailMessage", List("email", "ann@"))))
    )
    val listed = KeycloakProblem.of(
      """{"errors":[{"field":"firstName","errorMessage":"error-user-attribute-required","params":["firstName"]},{"field":"lastName","errorMessage":"error-invalid-length","params":["lastName",1,255]}]}"""
    )
    assertEquals(
      listed.fields.map(field => field.field -> field.params),
      List("firstName" -> List("firstName"), "lastName" -> List("lastName", "1", "255"))
    )
    assertEquals(listed.describe("refused"), "refused (firstName: error-user-attribute-required, lastName: error-invalid-length)")
  }

  test("keeps nothing of a body that is not JSON") {
    assertEquals(KeycloakProblem.of("<html>access_token=abc</html>"), KeycloakProblem())
  }
}
