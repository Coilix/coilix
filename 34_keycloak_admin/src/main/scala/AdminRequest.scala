package dev.coilix.keycloak.admin

import cats.syntax.all.*
import io.circe.Decoder
import io.circe.DecodingFailure
import io.circe.Encoder
import io.circe.Error
import io.circe.ParsingFailure
import io.circe.jawn
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import scodec.bits.ByteVector

/**
 * One Admin API call: the method, the path, the query, the body and how a successful answer is read. The services build them;
 * an application sends its own for an endpoint the services do not cover:
 *
 * ```scala
 * client.send(AdminRequest.read[Int](AdminMethod.Get, AdminPath.realm("shop") / "users" / "count"))
 * ```
 *
 * @param method
 *   the HTTP method
 * @param path
 *   the path from the address of Keycloak
 * @param query
 *   the query parameters, in order
 * @param body
 *   the body, if any
 * @param read
 *   turns a successful answer into the result
 */
case class AdminRequest[A](
  method: AdminMethod,
  path:   AdminPath,
  query:  List[(String, String)],
  body:   Option[AdminBody],
  read: (AdminOperation, AdminReply) => Either[KeycloakError, A]
) {

  /** The operation of the call, for errors and logs. */
  def operation: AdminOperation = AdminOperation(method, path.template)

  /** This request with the query parameters that have a value. */
  def withQuery(parameters: (String, Option[String])*): AdminRequest[A] =
    copy(query = query ++ parameters.collect { case (name, Some(value)) => name -> value })

  /** This request with the parameters `first` and `max` of `page`. */
  def paged(page: Page): AdminRequest[A] = withQuery(page.parameters*)

  /** This request with `briefRepresentation`. */
  def brief(value: Boolean): AdminRequest[A] = withQuery("briefRepresentation" -> Some(value.toString))

  /** This request with `search`, when set. */
  def search(text: Option[String]): AdminRequest[A] = withQuery("search" -> text)

  /** This request with `value` as its JSON body. */
  def withJson[B: Encoder](value: B): AdminRequest[A] = copy(body = Some(AdminBody.Document(Encoder[B].apply(value))))

  /** This request with `text` as its plain text body. */
  def withText(text: String): AdminRequest[A] = copy(body = Some(AdminBody.Text(text)))

  /** This request with the form fields that have a value as its body. */
  def withForm(fields: (String, Option[String])*): AdminRequest[A] =
    copy(body = Some(AdminBody.Form(fields.toList.collect { case (name, Some(value)) => name -> value })))

  /** This request with the form fields that have a value and `files` as its multipart body. */
  def withMultipart(files: List[AdminFile], fields: (String, Option[String])*): AdminRequest[A] =
    copy(body = Some(AdminBody.Multipart(fields.toList.collect { case (name, Some(value)) => name -> value }, files)))
}

/** Builders of [[dev.coilix.keycloak.admin.AdminRequest]] by what the answer holds. */
object AdminRequest {

  /** A call whose answer is a JSON document of type `A`. */
  def read[A: Decoder](method: AdminMethod, path: AdminPath): AdminRequest[A] =
    AdminRequest(method, path, Nil, None, (operation, reply) => decoded[A](operation, reply.body))

  /** A call whose answer is plain text, such as an exported descriptor. */
  def text(method: AdminMethod, path: AdminPath): AdminRequest[String] =
    AdminRequest(method, path, Nil, None, (_, reply) => Right(reply.body))

  /** A call whose answer is binary, such as a key store. */
  def bytes(method: AdminMethod, path: AdminPath): AdminRequest[ByteVector] =
    AdminRequest(method, path, Nil, None, (_, reply) => Right(reply.content))

  /** A call whose answer has no content that matters. */
  def run(method: AdminMethod, path: AdminPath): AdminRequest[Unit] =
    AdminRequest(method, path, Nil, None, (_, _) => Right(()))

  /**
   * A `POST` that creates a resource, answered with its id from the last segment of `Location`; a `Location` without a segment
   * after the path of the request is `CreatedWithoutId`.
   */
  def create[I](path: AdminPath, id: String => I): AdminRequest[I] =
    AdminRequest(AdminMethod.Post, path, Nil, None, (operation, reply) => createdId(operation, reply.location, path).map(id))

  private def decoded[A: Decoder](operation: AdminOperation, body: String): Either[KeycloakError, A] =
    jawn.decode[A](if (body.isBlank) "null" else body).leftMap(failure => KeycloakError.Unreadable(operation, reason(failure)))

  private def reason(failure: Error): String =
    failure match {
      case decoding: DecodingFailure => s"${decoding.message} at ${decoding.pathToRootString.getOrElse("the root")}"
      case _:        ParsingFailure  => "the body is not JSON"
    }

  private def createdId(operation: AdminOperation, location: Option[String], path: AdminPath): Either[KeycloakError, String] =
    location
      .map(_.stripSuffix("/"))
      .map(value => URLDecoder.decode(value.substring(value.lastIndexOf('/') + 1), StandardCharsets.UTF_8))
      .filter(id => id.nonEmpty && !path.segments.lastOption.map(_.text).contains(id))
      .toRight(KeycloakError.CreatedWithoutId(operation, location))
}
