package dev.coilix.web

import cats.data.EitherT
import cats.effect.IO
import cats.syntax.all.*
import dev.coilix.annotation.Slf4s
import dev.coilix.common.EitherIO
import dev.coilix.common.TypeInfo
import dev.coilix.common.validation.Validator
import dev.coilix.security.AccessContext
import dev.coilix.security.PermissionIndex
import dev.coilix.security.Principal
import dev.coilix.security.PrincipalMapper
import dev.coilix.security.SecuredUser

/**
 * The steps of an endpoint made by [[dev.coilix.web.HttpEndpoints]]: reading its parameters, calling the method and writing
 * its result. The generated code calls these methods, so applications do not.
 */
@Slf4s
object EndpointSupport {

  /** Reads the parameters and calls the method with `arguments`, then writes its result with `respond`. */
  def run[R](call: EndpointCall)(arguments: => EitherIO[HttpProblem, R])(respond: R => IO[HttpResponse]): IO[HttpResponse] =
    IO.defer(arguments.value).flatMap(_.fold(
      problem => IO.pure(problem.response(call.context.requestId, call.beans.translator, call.context.languages)),
      respond
    ))

  /** A parameter read without effects, as a step of [[dev.coilix.web.EndpointSupport.run]]. */
  def read[A](value: Either[HttpProblem, A]): EitherIO[HttpProblem, A] = EitherT.fromEither[IO](value)

  /** The result of the method, called when the parameters are read. */
  def invoke[R](result: => R): EitherIO[HttpProblem, R] = EitherT.liftF(IO(result))

  /**
   * The user of the application of the request, made by its [[dev.coilix.security.PrincipalMapper]] bean once per request,
   * none without a principal; a refusal of the mapper answers `401`, `403` or `503`.
   */
  def subject[A](context: RequestContext, beans: WebBeans)(using
    mapper: TypeInfo[PrincipalMapper[A]]
  ): EitherIO[HttpProblem, Option[A]] =
    context.principal.traverse(principal =>
      beans.bean[PrincipalMapper[A]].map(principal, context.access).leftMap(HttpProblem.refused)
    )

  /** The principal of the request as a user with the roles of the application, for endpoints that take no user of their own. */
  def principalSubject(context: RequestContext, beans: WebBeans): EitherIO[HttpProblem, Option[SecuredUser]] =
    EitherT.rightT(context.principal.map(beans.bean[PermissionIndex].userOf))

  /** The path variable `name`. */
  def path[A](call: EndpointCall, name: String)(using decoder: ParamDecoder[A]): Either[HttpProblem, A] =
    call.pathValues.get(name).toRight(HttpProblem.missingParameter(name)).flatMap(decoded(name, _))

  /** The query parameter `name`, which is required. */
  def query[A](call: EndpointCall, name: String)(using decoder: ParamDecoder[A]): Either[HttpProblem, A] =
    queryOption[A](call, name).flatMap(_.toRight(HttpProblem.missingParameter(name)))

  /** The query parameter `name`, if the request has it. */
  def queryOption[A](call: EndpointCall, name: String)(using decoder: ParamDecoder[A]): Either[HttpProblem, Option[A]] =
    call.request.query.get(name).flatMap(_.headOption).traverse(decoded(name, _))

  /** Every value of the query parameter `name`. */
  def queryList[A](call: EndpointCall, name: String)(using decoder: ParamDecoder[A]): Either[HttpProblem, List[A]] =
    call.request.query.getOrElse(name, Nil).traverse(decoded(name, _))

  /** The header `name`, which is required. */
  def header[A](call: EndpointCall, name: String)(using decoder: ParamDecoder[A]): Either[HttpProblem, A] =
    headerOption[A](call, name).flatMap(_.toRight(HttpProblem.missingParameter(name)))

  /** The header `name`, if the request has it. */
  def headerOption[A](call: EndpointCall, name: String)(using decoder: ParamDecoder[A]): Either[HttpProblem, Option[A]] =
    call.request.header(name).traverse(decoded(name, _))

  /** The body. */
  def body[A](call: EndpointCall)(using reader: BodyReader[A]): Either[HttpProblem, A] =
    reader.read(call.body).left.map(HttpProblem.badBody)

  /** The body, checked by its validator. */
  def validBody[A](call: EndpointCall)(using reader: BodyReader[A], validator: Validator[A]): Either[HttpProblem, A] =
    body[A](call).flatMap(validator.validate(_).left.map(HttpProblem.invalid))

  /** The principal, which the access rule of a non-public endpoint guarantees. */
  def principal(call: EndpointCall): Either[HttpProblem, Principal] =
    call.context.principal.toRight(HttpProblem.unauthenticated)

  /** The principal, if the request has one. */
  def principalOption(call: EndpointCall): Either[HttpProblem, Option[Principal]] = Right(call.context.principal)

  /** The values of the request for the permission resolver. */
  def access(call: EndpointCall): Either[HttpProblem, AccessContext] = Right(call.context.access)

  /** The context of the request. */
  def context(call: EndpointCall): Either[HttpProblem, RequestContext] = Right(call.context)

  /** Writes the value of the method as `200`. */
  def value[A](call: EndpointCall, result: IO[A])(using writer: BodyWriter[A]): IO[HttpResponse] =
    result.flatMap(body => written(call, Response.ok(body)))

  /** Answers `204` once the method completes. */
  def unit(call: EndpointCall, result: IO[Unit]): IO[HttpResponse] = result.as(HttpResponse(Status.NoContent))

  /** Writes the response of the method. */
  def response[A](call: EndpointCall, result: IO[Response[A]])(using writer: BodyWriter[A]): IO[HttpResponse] =
    result.flatMap(written(call, _))

  /** Writes the response of the method, or its error through `errors`. */
  def either[E, A](call: EndpointCall, result: EitherIO[E, Response[A]], errors: ErrorHandling[E])(using
    writer: BodyWriter[A]
  ): IO[HttpResponse] =
    result.value.flatMap(_.fold(failed(call, _, errors), written(call, _)))

  private def failed[E](call: EndpointCall, error: E, errors: ErrorHandling[E]): IO[HttpResponse] =
    errors
      .problemOf(error, call.beans.fallback)
      .fold(unhandled(call, error))(problem =>
        IO.pure(problem.response(call.context.requestId, call.beans.translator, call.context.languages))
      )

  private def unhandled[E](call: EndpointCall, error: E): IO[HttpResponse] =
    logF.error(s"No converter handles the error $error of ${call.request.method.name} ${call.request.path}") *>
      IO.pure(HttpProblem.internal.response(call.context.requestId, call.beans.translator, call.context.languages))

  private def written[A](call: EndpointCall, response: Response[A])(using writer: BodyWriter[A]): IO[HttpResponse] =
    IO.pure(
      response.body.fold(HttpResponse(response.status))(body =>
        HttpResponse.bytes(response.status, writer.mediaType, writer.write(body))
      ).withHeaders(response.headers)
    )

  private def decoded[A](name: String, text: String)(using decoder: ParamDecoder[A]): Either[HttpProblem, A] =
    decoder.decode(text).left.map(HttpProblem.badParameter(name, _))
}
