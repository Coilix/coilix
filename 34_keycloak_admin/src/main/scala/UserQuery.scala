package dev.coilix.keycloak.admin

/**
 * The filters of a user search (`GET /users` and `GET /users/count`). Filters left empty are not sent.
 *
 * @param search
 *   text searched in the user name, names and e-mail, or `"id:<id>"`
 * @param exact
 *   whether `username`, `email`, `firstName` and `lastName` must match exactly
 * @param idpAlias
 *   the alias of an identity provider the user is linked to
 * @param idpUserId
 *   the id of the user at that provider
 * @param attributes
 *   attribute values the user must have, sent as `q=name:value ...`
 * @param createdAfter
 *   users created after this date, as Keycloak accepts it
 * @param createdBefore
 *   users created before this date, as Keycloak accepts it
 * @param briefRepresentation
 *   whether Keycloak leaves out the attributes and other details, for faster lists
 */
case class UserQuery(
  search:              Option[String]      = None,
  username:            Option[String]      = None,
  email:               Option[String]      = None,
  firstName:           Option[String]      = None,
  lastName:            Option[String]      = None,
  exact:               Option[Boolean]     = None,
  enabled:             Option[Boolean]     = None,
  emailVerified:       Option[Boolean]     = None,
  idpAlias:            Option[String]      = None,
  idpUserId:           Option[String]      = None,
  attributes:          Map[String, String] = Map.empty,
  createdAfter:        Option[String]      = None,
  createdBefore:       Option[String]      = None,
  briefRepresentation: Option[Boolean]     = None
) {

  /** The filters as query parameters, for the count without `briefRepresentation`. */
  def filters: List[(String, Option[String])] =
    List(
      "search"        -> search,
      "username"      -> username,
      "email"         -> email,
      "firstName"     -> firstName,
      "lastName"      -> lastName,
      "exact"         -> exact.map(_.toString),
      "enabled"       -> enabled.map(_.toString),
      "emailVerified" -> emailVerified.map(_.toString),
      "idpAlias"      -> idpAlias,
      "idpUserId"     -> idpUserId,
      "q"             -> Option.when(attributes.nonEmpty)(attributes.toList.sorted.map((name, value) => s"$name:$value").mkString(" ")),
      "createdAfter"  -> createdAfter,
      "createdBefore" -> createdBefore
    )

  /** The filters and `briefRepresentation`, for the list. */
  def parameters: List[(String, Option[String])] = filters :+ ("briefRepresentation" -> briefRepresentation.map(_.toString))
}

/** Common searches. */
object UserQuery {

  /** The user with exactly the user name `username`. */
  def byUsername(username: String): UserQuery = UserQuery(username = Some(username), exact = Some(true))

  /** The users with exactly the e-mail `email`. */
  def byEmail(email: String): UserQuery = UserQuery(email = Some(email), exact = Some(true))
}
