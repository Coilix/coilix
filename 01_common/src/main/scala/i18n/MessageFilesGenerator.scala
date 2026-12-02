package dev.coilix.common
package i18n

import cats.effect.ExitCode
import cats.effect.IO
import cats.effect.IOApp
import cats.syntax.all.*
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.util.Locale
import org.slf4j.LoggerFactory

/**
 * Writes the message files of a module from its [[dev.coilix.common.i18n.MessageCatalog]] objects: for each language one file
 * with every key of the code, the English text above it and the texts already translated, so a translator fills in only the
 * empty ones. Keys no longer in the code are left out. Run it on the classpath of the module, with the resources directory of
 * its sources, the base name of the files and the languages:
 *
 * ```
 * sbt "shop/runMain dev.coilix.common.i18n.MessageFilesGenerator shop/src/main/resources messages pl de"
 * ```
 *
 * The catalogs are those listed in `META-INF/coilix/message-catalogs` of the resources directory.
 */
object MessageFilesGenerator extends IOApp {

  private val log = LoggerFactory.getLogger(getClass)

  /** Writes the files for the arguments `<resources directory> <base name> <language>...`, or fails with other arguments. */
  override def run(arguments: List[String]): IO[ExitCode] =
    arguments match {
      case resources :: baseName :: languages if languages.nonEmpty =>
        generate(Path.of(resources), baseName, languages.map(Locale.forLanguageTag), getClass.getClassLoader)
          .flatTap(paths => IO(log.info("Wrote {}", paths.mkString(", "))))
          .as(ExitCode.Success)
      case _                                                        =>
        IO(log.error("Expected arguments: <resources directory> <base name> <language>...")).as(ExitCode.Error)
    }

  /** Writes the file of each of `locales` under `resources` and returns their paths. */
  def generate(resources: Path, baseName: String, locales: List[Locale], classLoader: ClassLoader): IO[List[Path]] =
    for {
      listing  <- readIfPresent(resources.resolve(MessageCatalog.listing))
      catalogs <- MessageCatalogs.load(listing.getOrElse(""), classLoader)
      paths    <- locales.traverse(locale => write(resources, baseName, locale, catalogs.flatMap(_.definitions)))
    } yield paths

  private def write(resources: Path, baseName: String, locale: Locale, definitions: List[MessageDefinition]): IO[Path] = {
    val path = resources.resolve(MessageFilesCheck.fileName(baseName, locale))
    readIfPresent(path).flatMap { content =>
      val existing = content.fold(MessageFile(Map.empty, Map.empty))(MessageFile.parse)
      IO.blocking {
        Files.createDirectories(path.getParent)
        Files.writeString(path, MessageFile.render(definitions, locale, existing), StandardCharsets.UTF_8)
      }
    }
  }

  private def readIfPresent(path: Path): IO[Option[String]] =
    IO.blocking(Option.when(Files.exists(path))(Files.readString(path, StandardCharsets.UTF_8)))
}
