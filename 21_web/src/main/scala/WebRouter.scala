package dev.coilix.web

import cats.data.EitherT
import cats.effect.IO
import dev.coilix.annotation.Slf4s
import dev.coilix.common.EitherIO
import dev.coilix.security.AccessContext
import dev.coilix.security.AccessDecision
import dev.coilix.security.AccessPolicy
import dev.coilix.security.AuthenticationError
import dev.coilix.security.Authenticator
import dev.coilix.security.Principal

/**
 * Sends a request to its endpoint: it finds the endpoint by method and path, authenticates the credentials, asks the
 * [[dev.coilix.security.AccessPolicy]] for the rule of the endpoint, reads the body and answers failures with problems.
 *
 * @param endpoints
 *   the endpoints of the controllers
 * @param credentials
 *   reads the credentials of a request
 * @param authenticator
 *   turns the credentials into a principal
 * @param policy
 *   decides on the access rules
 * @param beans
 *   the beans the endpoints look up
 * @param settings
 *   the web settings
 */
@Slf4s
case class WebRouter(
  endpoints:     List[Endpoint[?]],
  credentials:   CredentialsReader,
  authenticator: Authenticator,
  policy:        AccessPolicy,
  beans:         WebBeans,
  settings:      WebSettings
) {

  /** The response of the endpoint of the request, or a problem. */
  def handle(request: HttpRequest, requestId: String): IO[HttpResponse] = {
    val matching = endpoints.flatMap(endpoint => endpoint.template.matches(request.path).map(endpoint -> _))
    matching.find(_._1.method == request.method) match {
      case Some((endpoint, values))  => called(endpoint, values, request, requestId).handleErrorWith(failed(request, requestId, _))
      case None if matching.nonEmpty =>
        IO.pure(answer(HttpProblem.methodNotAllowed(request.method.name, request.path), request, requestId).withHeader(
          "Allow",
          matching.map(_._1.method.name).distinct.mkString(", ")
        ))
      case None                      => IO.pure(answer(HttpProblem.notFound(request.path), request, requestId))
    }
  }

  /** The path template of the endpoint that serves the request, such as `/vehicles/{vin}`, none when no endpoint does. */
  def templateOf(request: HttpRequest): Option[String] =
    endpoints.find(endpoint => endpoint.method == request.method && endpoint.template.matches(request.path).isDefined)
      .map(_.template.toString)

  private def called[U](
    endpoint:  Endpoint[U],
    values:    Map[String, String],
    request:   HttpRequest,
    requestId: String
  ): IO[HttpResponse] =
    authenticated(request).value.flatMap {
      case Left(error)      => refused(request, requestId, error)
      case Right(principal) =>
        val context = RequestContext.of(requestId, principal, request)
        endpoint.subject(context, beans).value.flatMap {
          case Left(problem) =>
            logF.info(s"Refused the user of ${endpoint.route}: ${problem.message}").as(answered(problem, context))
          case Right(user)   => authorized(endpoint, user, values, request, context)
        }
    }

  private def refused(request: HttpRequest, requestId: String, error: AuthenticationError): IO[HttpResponse] =
    error match {
      case AuthenticationError.Unavailable(_) =>
        logF.warn(s"Could not check credentials of ${request.method.name} ${request.path}: ${error.message}").as(
          answer(HttpProblem.authenticationUnavailable, request, requestId)
        )
      case _                                  =>
        logF.info(s"Refused credentials of ${request.method.name} ${request.path}: ${error.message}").as(
          answer(HttpProblem.unauthenticated, request, requestId)
        )
    }

  private def authorized[U](
    endpoint: Endpoint[U],
    user:     Option[U],
    values:   Map[String, String],
    request:  HttpRequest,
    context:  RequestContext
  ): IO[HttpResponse] =
    policy.decide(endpoint.rule, user.map(endpoint.secured), context.access).flatMap {
      case AccessDecision.Granted                       =>
        withBody(request, context)(body => endpoint.handle(EndpointCall(request, body, values, context, beans), user))
      case AccessDecision.Unauthenticated               => IO.pure(answered(HttpProblem.unauthenticated, context))
      case AccessDecision.Forbidden(roles, permissions) =>
        logF.info(
          s"Forbade ${endpoint.route} without roles ${roles.map(_.name).mkString(", ")} or permissions ${permissions.mkString(", ")}"
        )
          .as(answered(HttpProblem.forbidden, context))
    }

  private def withBody(request: HttpRequest, context: RequestContext)(answer: Array[Byte] => IO[HttpResponse]): IO[HttpResponse] =
    request.body.take(settings.maxBodySize.toLong + 1).compile.to(Array).flatMap { bytes =>
      if (bytes.length > settings.maxBodySize) IO.pure(answered(HttpProblem.bodyTooLarge(settings), context)) else answer(bytes)
    }

  private def authenticated(request: HttpRequest): EitherIO[AuthenticationError, Option[Principal]] =
    EitherT.fromEither[IO](credentials.read(request)).flatMap {
      case None        => EitherT.rightT(None)
      case Some(found) => authenticator.authenticate(found).map(Some(_))
    }

  private def failed(request: HttpRequest, requestId: String, error: Throwable): IO[HttpResponse] =
    logF.error(s"${request.method.name} ${request.path} failed (errorId $requestId)", error).as(
      answer(if (settings.includeDetails) HttpProblem.failure(error) else HttpProblem.internal, request, requestId)
    )

  private def answer(problem: HttpProblem, request: HttpRequest, requestId: String): HttpResponse =
    answered(problem, RequestContext.of(requestId, None, request))

  private def answered(problem: HttpProblem, context: RequestContext): HttpResponse =
    problem.response(context.requestId, beans.translator, context.languages)
}
