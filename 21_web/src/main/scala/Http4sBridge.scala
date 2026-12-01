package dev.coilix.web

import cats.data.Kleisli
import cats.effect.IO
import org.http4s.Header
import org.http4s.Headers
import org.http4s.HttpApp
import org.http4s.Request
import org.typelevel.ci.CIString

/** Turns requests and responses of http4s into those of Coilix and back, so the rest of the module does not see http4s. */
private[web] object Http4sBridge {

  /** The http4s application that answers with `handle`. */
  def app(handle: HttpRequest => IO[HttpResponse]): HttpApp[IO] =
    Kleisli((request: Request[IO]) =>
      HttpMethod
        .named(request.method.name)
        .fold(IO.pure(HttpResponse.text(Status.MethodNotAllowed, s"${request.method.name} is not supported")))(method =>
          handle(requestOf(method, request))
        )
        .map(responseOf)
    )

  private def requestOf(method: HttpMethod, request: Request[IO]): HttpRequest =
    HttpRequest(
      method,
      request.uri.path.renderString,
      request.multiParams.view.mapValues(_.toList).toMap,
      request.headers.headers.groupBy(_.name.toString.toLowerCase).view.mapValues(_.map(_.value).mkString(",")).toMap,
      request.body
    )

  private def responseOf(response: HttpResponse): org.http4s.Response[IO] =
    org.http4s.Response[IO](
      status  = org.http4s.Status.fromInt(response.status.code).getOrElse(org.http4s.Status.InternalServerError),
      headers = Headers(response.headers.toList.map((name, value) => Header.Raw(CIString(name), value))),
      body    = response.body
    )
}
