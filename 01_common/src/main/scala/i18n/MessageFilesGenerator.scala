package dev.coilix.common
package i18n

import cats.effect.ExitCode
import cats.effect.IO
import cats.effect.IOApp
import cats.syntax.all.*
import dev.coilix.common.logging.IOLogger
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
 * sbt "shop/runMain dev.coilix.common.i18n.MessageFilesGenerator shop/src/main/resources messages com.example.shop pl de"
 * ```
 *
 * The catalogs are those of [[dev.coilix.common.i18n.MessageCatalogs]] in the package of the module and its subpackages.
 */
object MessageFilesGenerator extends IOApp {

  private val logF = IOLogger(LoggerFactory.getLogger(getClass))

  /**
   * Writes the files for the arguments `<resources directory> <base name> <package> <language>...`, or fails with other
   * arguments.
   */
  override def run(arguments: List[String]): IO[ExitCode] =
    arguments match {
      case resources :: baseName :: packageName :: languages if languages.nonEmpty =>
        generate(Path.of(resources), baseName, MessageCatalogs.inPackage(packageName), languages.map(Locale.forLanguageTag))
          .flatTap(paths => logF.info(s"Wrote ${paths.mkString(", ")}"))
          .as(ExitCode.Success)
      case _                                                                       =>
        logF.error("Expected arguments: <resources directory> <base name> <package> <language>...").as(ExitCode.Error)
    }

  /** Writes the file of each of `locales` under `resources` with the messages of `catalogs` and returns their paths. */
  def generate(resources: Path, baseName: String, catalogs: List[MessageCatalog], locales: List[Locale]): IO[List[Path]] =
    locales.traverse(locale => write(resources, baseName, locale, catalogs.flatMap(_.definitions)))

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
