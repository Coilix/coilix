package dev.coilix.keycloak.admin

import dev.coilix.common.EitherIO
import dev.coilix.keycloak.admin.model.ClientCertificate
import dev.coilix.keycloak.admin.model.IdentityProvider
import dev.coilix.keycloak.admin.model.IdentityProviderMapper
import dev.coilix.keycloak.admin.model.KeyUpload
import dev.coilix.keycloak.admin.model.ManagementPermissions
import dev.coilix.keycloak.admin.model.MapperType
import io.circe.Json

/**
 * The identity providers of a realm (`/admin/realms/{realm}/identity-provider`), addressed by alias.
 *
 * @param client
 *   sends the calls
 * @param realm
 *   the path of the realm
 */
case class IdentityProvidersApi(client: KeycloakAdminClient, realm: AdminPath) {

  private val root: AdminPath = realm / "identity-provider"

  private val instances: AdminPath = root / "instances"

  /** The providers that match `query`, one page. */
  def list(
    query: IdentityProviderQuery = IdentityProviderQuery(),
    page:  Page                  = Page()
  ): EitherIO[KeycloakError, List[IdentityProvider]] =
    client.send(AdminRequest.read[List[IdentityProvider]](AdminMethod.Get, instances).withQuery(query.parameters*).paged(page))

  /** Creates `provider`; `Conflict` when the alias is taken. */
  def create(provider: IdentityProvider): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Post, instances).withJson(provider.copy(internalId = None)))

  /** The provider `alias`. */
  def get(alias: String): EitherIO[KeycloakError, IdentityProvider] =
    client.send(AdminRequest.read[IdentityProvider](AdminMethod.Get, provider(alias)))

  /** Replaces the provider `alias` with `changed`, usually a provider read and copied. */
  def update(alias: String, changed: IdentityProvider): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Put, provider(alias)).withJson(changed))

  /** Deletes the provider `alias` with its mappers and the links of users to it. */
  def delete(alias: String): EitherIO[KeycloakError, Unit] = client.send(AdminRequest.run(AdminMethod.Delete, provider(alias)))

  /** Reads the certificate or public key of `upload`, such as the signing certificate of a SAML provider, without storing it. */
  def uploadCertificate(upload: KeyUpload): EitherIO[KeycloakError, ClientCertificate] =
    client.send(
      AdminRequest
        .read[ClientCertificate](AdminMethod.Post, root / "upload-certificate")
        .withMultipart(List(AdminFile("file", "upload", upload.content)), upload.fields*)
    )

  /**
   * Reads the settings of a provider from its discovery document or metadata, such as `fromUrl` of an OpenID Connect server, for
   * a `providerId` such as `oidc` or `saml`.
   */
  def importConfig(providerId: String, fromUrl: String): EitherIO[KeycloakError, Map[String, String]] =
    client.send(
      AdminRequest
        .read[Map[String, String]](AdminMethod.Post, root / "import-config")
        .withJson(Json.obj("providerId" -> Json.fromString(providerId), "fromUrl" -> Json.fromString(fromUrl)))
    )

  /** The provider `alias` exported in `format`, such as the SAML SP descriptor. */
  def exported(alias: String, format: Option[String] = None): EitherIO[KeycloakError, String] =
    client.send(AdminRequest.text(AdminMethod.Get, provider(alias) / "export").withQuery("format" -> format))

  /** Reads the keys of the provider `alias` again; whether it has keys to reload. */
  def reloadKeys(alias: String): EitherIO[KeycloakError, Boolean] =
    client.send(AdminRequest.read[Boolean](AdminMethod.Get, provider(alias) / "reload-keys"))

  /** The description of the provider type `providerId`, such as `oidc`. */
  def providerType(providerId: String): EitherIO[KeycloakError, Json] =
    client.send(AdminRequest.read[Json](AdminMethod.Get, root / "providers" / ("provider_id" -> providerId)))

  /** The mapper types the provider `alias` accepts, by id. */
  def mapperTypes(alias: String): EitherIO[KeycloakError, Map[String, MapperType]] =
    client.send(AdminRequest.read[Map[String, MapperType]](AdminMethod.Get, provider(alias) / "mapper-types"))

  /** The mappers of the provider `alias`. */
  def mappers(alias: String): EitherIO[KeycloakError, List[IdentityProviderMapper]] =
    client.send(AdminRequest.read[List[IdentityProviderMapper]](AdminMethod.Get, provider(alias) / "mappers"))

  /** Creates `mapper` on the provider it names and returns its id. */
  def createMapper(mapper: IdentityProviderMapper): EitherIO[KeycloakError, String] =
    client.send(AdminRequest.create(provider(mapper.identityProviderAlias) / "mappers", identity).withJson(mapper.copy(id = None)))

  /** The mapper `id` of the provider `alias`. */
  def mapper(alias: String, id: String): EitherIO[KeycloakError, IdentityProviderMapper] =
    client.send(AdminRequest.read[IdentityProviderMapper](AdminMethod.Get, mapperPath(alias, id)))

  /** Replaces the mapper `id` of the provider `alias` with `changed`. */
  def updateMapper(alias: String, id: String, changed: IdentityProviderMapper): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Put, mapperPath(alias, id)).withJson(changed.copy(id = Some(id))))

  /** Deletes the mapper `id` of the provider `alias`. */
  def deleteMapper(alias: String, id: String): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Delete, mapperPath(alias, id)))

  /** Whether fine-grained admin permissions manage the provider `alias`. */
  def managementPermissions(alias: String): EitherIO[KeycloakError, ManagementPermissions] =
    client.send(AdminRequest.read[ManagementPermissions](AdminMethod.Get, provider(alias) / "management" / "permissions"))

  /** Turns fine-grained admin permissions of the provider `alias` on or off and returns them. */
  def manage(alias: String, enabled: Boolean): EitherIO[KeycloakError, ManagementPermissions] =
    client.send(
      AdminRequest
        .read[ManagementPermissions](AdminMethod.Put, provider(alias) / "management" / "permissions")
        .withJson(ManagementPermissions(enabled))
    )

  private def provider(alias: String): AdminPath = instances / ("alias" -> alias)

  private def mapperPath(alias: String, id: String): AdminPath = provider(alias) / "mappers" / ("id" -> id)
}
