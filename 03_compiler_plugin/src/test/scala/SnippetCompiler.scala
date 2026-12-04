package dev.coilix.compiler

import dotty.tools.dotc.Main
import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

final class SnippetCompiler(withEffectfulLogger: Boolean = false) {

  def errors(source: String): List[String] = compiled(source)._1

  def compiled(source: String): (List[String], Path) = {
    val output = Files.createTempDirectory("coilix-out")
    (Main.process(arguments(writeSource(source), output).toArray).allErrors.map(_.message), output)
  }

  private def arguments(sourceFile: Path, output: Path): List[String] =
    List(
      s"-Xplugin:${locationOf(classOf[CoilixCompilerPlugin])}",
      "-Xplugin-require:coilix",
      "-classpath",
      classpath,
      "-d",
      output.toString,
      sourceFile.toString
    )

  private def classpath: String = (List(classOf[Option[?]], classOf[CanEqual[?, ?]], classOf[org.slf4j.Logger]) ++ effectfulClasses)
    .map(locationOf)
    .distinct
    .mkString(File.pathSeparator)

  private def effectfulClasses: List[Class[?]] =
    if (withEffectfulLogger) {
      List(
        classOf[dev.coilix.common.logging.IOLogger],
        classOf[cats.effect.IO[?]],
        classOf[cats.effect.kernel.Sync[?]],
        classOf[cats.effect.std.Console[?]],
        classOf[cats.Functor[?]],
        classOf[cats.kernel.Eq[?]]
      )
    } else {
      Nil
    }

  private def writeSource(source: String): Path =
    Files.writeString(Files.createTempDirectory("coilix-src").resolve("Snippet.scala"), source)

  private def locationOf(cls: Class[?]): Path =
    Paths.get(cls.getProtectionDomain.getCodeSource.getLocation.toURI)
}
