package dev.coilix.keycloak.admin

import dev.coilix.common.EitherIO
import dev.coilix.config.enums.EnumResolver
import dev.coilix.keycloak.admin.model.Protocol
import dev.coilix.keycloak.admin.model.ProtocolMapper

/**
 * The protocol mappers of a client or a client scope (`.../protocol-mappers`); both have the same operations.
 *
 * @param client
 *   sends the calls
 * @param owner
 *   the path of the client or client scope
 */
case class ProtocolMappersApi(client: KeycloakAdminClient, owner: AdminPath) {

  private val mappers: AdminPath = owner / "protocol-mappers"

  /** All mappers. */
  def list: EitherIO[KeycloakError, List[ProtocolMapper]] =
    client.send(AdminRequest.read[List[ProtocolMapper]](AdminMethod.Get, mappers / "models"))

  /** The mappers of the protocol `protocol`, such as `openid-connect`. */
  def ofProtocol(protocol: Protocol): EitherIO[KeycloakError, List[ProtocolMapper]] =
    client.send(AdminRequest.read[List[ProtocolMapper]](
      AdminMethod.Get,
      mappers / "protocol" / ("protocol" -> EnumResolver.nameOf(protocol))
    ))

  /** Creates `mapper` and returns its id; `Conflict` when a mapper has the name. */
  def create(mapper: ProtocolMapper): EitherIO[KeycloakError, String] =
    client.send(AdminRequest.create(mappers / "models", identity).withJson(mapper.copy(id = None)))

  /** Creates all `created` in one call. */
  def createAll(created: List[ProtocolMapper]): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Post, mappers / "add-models").withJson(created.map(_.copy(id = None))))

  /** The mapper `id`. */
  def get(id: String): EitherIO[KeycloakError, ProtocolMapper] =
    client.send(AdminRequest.read[ProtocolMapper](AdminMethod.Get, mapper(id)))

  /** Replaces the mapper `id` with `changed`. */
  def update(id: String, changed: ProtocolMapper): EitherIO[KeycloakError, Unit] =
    client.send(AdminRequest.run(AdminMethod.Put, mapper(id)).withJson(changed.copy(id = Some(id))))

  /** Deletes the mapper `id`. */
  def delete(id: String): EitherIO[KeycloakError, Unit] = client.send(AdminRequest.run(AdminMethod.Delete, mapper(id)))

  private def mapper(id: String): AdminPath = mappers / "models" / ("id" -> id)
}
