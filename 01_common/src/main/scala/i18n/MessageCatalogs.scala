package dev.coilix.common
package i18n

import cats.effect.IO
import cats.syntax.all.*

/** Loads the [[dev.coilix.common.i18n.MessageCatalog]] objects named in a listing of catalogs. */
object MessageCatalogs {

  /** The catalog objects named in `listing`, one full object name in each line; empty lines and `#` comments are left out. */
  def load(listing: String, classLoader: ClassLoader): IO[List[MessageCatalog]] =
    names(listing).traverse(name => catalog(name, classLoader))

  /** The object names of `listing`. */
  def names(listing: String): List[String] =
    listing.linesIterator.map(_.trim).filter(line => line.nonEmpty && !line.startsWith("#")).toList

  private def catalog(name: String, classLoader: ClassLoader): IO[MessageCatalog] =
    IO.blocking(moduleOf(Class.forName(s"$name$$", true, classLoader))).flatMap {
      case catalog: MessageCatalog => IO.pure(catalog)
      case _ => IO.raiseError(CoilixException(s"$name is not an object that extends MessageCatalog"))
    }

  /** The single instance of an object, read from its static `MODULE$` field, which takes its class as an ignored receiver. */
  private def moduleOf(objectClass: Class[?]): Any = objectClass.getField("MODULE$").get(objectClass)
}
