package dev.coilix.keycloak.admin

import munit.FunSuite

final class UserQueryTest extends FunSuite {

  private def sent(parameters: List[(String, Option[String])]): List[(String, String)] =
    parameters.collect { case (name, Some(value)) => name -> value }

  test("sends every filter of a user search under the name of the Admin API") {
    val query = UserQuery(
      search        = Some("an"),
      username      = Some("ann"),
      email         = Some("ann@example.com"),
      firstName     = Some("Ann"),
      lastName      = Some("Clerk"),
      exact         = Some(false),
      enabled       = Some(true),
      emailVerified = Some(false),
      idpAlias      = Some("google"),
      idpUserId     = Some("g-1"),
      attributes    = Map("plant" -> "7"),
      createdAfter  = Some("2026-01-01"),
      createdBefore = Some("2026-12-31")
    )
    assertEquals(
      sent(query.filters),
      List(
        "search"        -> "an",
        "username"      -> "ann",
        "email"         -> "ann@example.com",
        "firstName"     -> "Ann",
        "lastName"      -> "Clerk",
        "exact"         -> "false",
        "enabled"       -> "true",
        "emailVerified" -> "false",
        "idpAlias"      -> "google",
        "idpUserId"     -> "g-1",
        "q"             -> "plant:7",
        "createdAfter"  -> "2026-01-01",
        "createdBefore" -> "2026-12-31"
      )
    )
  }

  test("sends briefRepresentation with the list but not with the count") {
    val query = UserQuery(briefRepresentation = Some(true))
    assertEquals((sent(query.filters), sent(query.parameters)), (Nil, List("briefRepresentation" -> "true")))
  }

  test("searches by exact e-mail") {
    assertEquals(sent(UserQuery.byEmail("ann@example.com").filters), List("email" -> "ann@example.com", "exact" -> "true"))
  }
}
