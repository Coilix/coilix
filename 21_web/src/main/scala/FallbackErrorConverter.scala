package dev.coilix.web

/**
 * The converter asked for an error of an endpoint after the converters of the endpoint and its trait and the problem of an
 * [[dev.coilix.web.HttpError]], one bean for the application; without it, or when it returns `None`, the error is answered
 * with `500`.
 */
trait FallbackErrorConverter extends HttpErrorConverter[Any]
