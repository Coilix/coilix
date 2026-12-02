package dev.coilix.keycloak.admin

import dev.coilix.common.EitherIO

/**
 * The texts of a realm that override the messages of its themes, by locale (`/admin/realms/{realm}/localization`), such as the
 * greeting on the sign-in page.
 *
 * @param client
 *   sends the calls
 * @param realm
 *   the path of the realm
 */
case class LocalizationApi(client: KeycloakAdminClient, realm: AdminPath) {

  private val localization: AdminPath = realm / "localization"

  /** The locales that have texts. */
  def locales: EitherIO[KeycloakError, List[String]] = client.send(AdminRequest.read[List[String]](AdminMethod.Get, localization))

  /** The texts of `locale` by key; with `fallback`, those of the default locale of the realm fill the missing ones. */
  def texts(locale: String, fallback: Boolean = false): EitherIO[KeycloakError, Map[String, String]] =
    client.send(
      AdminRequest
        .read[Map[String, String]](AdminMethod.Get, localePath(locale))
        .withQuery("useRealmDefaultLocaleFallback" -> Option.when(fallback)("true"))
    )

  /** Adds `texts` to `locale`, replacing those with the same keys. */
  def addTexts(locale: String, texts: Map[String, String]): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Post, localePath(locale)).withJson(texts))

  /** Deletes all texts of `locale`. */
  def deleteLocale(locale: String): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Delete, localePath(locale)))

  /** The text `key` of `locale`; `NotFound` when it has none. */
  def text(locale: String, key: String): EitherIO[KeycloakError, String] =
    client.send(AdminRequest.text(AdminMethod.Get, textPath(locale, key)))

  /** Sets the text `key` of `locale` to `value`. */
  def setText(locale: String, key: String, value: String): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Put, textPath(locale, key)).withText(value))

  /** Deletes the text `key` of `locale`. */
  def deleteText(locale: String, key: String): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Delete, textPath(locale, key)))

  private def localePath(locale: String): AdminPath = localization / ("locale" -> locale)

  private def textPath(locale: String, key: String): AdminPath = localePath(locale) / ("key" -> key)
}
