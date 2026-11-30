package dev.coilix.processing

import scala.util.Try

/** Loading exception types named in the configuration. */
private[processing] object ExceptionTypes {

  /** The class named `name`, or the problem when it is missing or is not a `Throwable`. */
  def load(name: String, loader: ClassLoader): Either[String, Class[?]] =
    Try(Class.forName(name, false, loader)).toEither.left
      .map(_ => s"no exception class $name")
      .filterOrElse(classOf[Throwable].isAssignableFrom, s"$name is not an exception class")
}
