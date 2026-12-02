package dev.coilix.keycloak.admin

/**
 * The filters of a client search (`GET /clients`). Filters left empty are not sent.
 *
 * @param clientId
 *   the `clientId`, exact unless `search`
 * @param search
 *   whether `clientId` is searched as a part
 * @param attributes
 *   attribute values the client must have, sent as `q=name:value ...`
 * @param viewableOnly
 *   whether to return only the clients the signed-in client may view
 */
case class ClientQuery(
  clientId:     Option[String]      = None,
  search:       Option[Boolean]     = None,
  attributes:   Map[String, String] = Map.empty,
  viewableOnly: Option[Boolean]     = None
) {

  /** The filters as query parameters. */
  def parameters: List[(String, Option[String])] =
    List(
      "clientId"     -> clientId,
      "search"       -> search.map(_.toString),
      "q"            -> Option.when(attributes.nonEmpty)(attributes.toList.sorted.map((name, value) => s"$name:$value").mkString(" ")),
      "viewableOnly" -> viewableOnly.map(_.toString)
    )
}
