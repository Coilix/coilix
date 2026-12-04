package dev.coilix.common
package registry

import java.net.JarURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.util.jar.JarFile
import scala.jdk.CollectionConverters.*
import scala.util.Try
import scala.util.Using

/** Reads the objects that the Coilix compiler plugin wrote down under `META-INF/coilix/registered` of the classpath. */
private[registry] object RegisteredObjects {

  val directory: String = "META-INF/coilix/registered"

  def all(classLoader: ClassLoader): List[RegisteredObject] =
    classLoader.getResources(directory).asScala.toList.flatMap(objectsAt).distinctBy(_.binaryName).sortBy(_.binaryName)

  def instanceOf(registered: RegisteredObject, classLoader: ClassLoader): Either[Throwable, Any] =
    Try(Class.forName(registered.binaryName, true, classLoader)).map(objectClass =>
      objectClass.getField("MODULE$").get(objectClass)
    ).toEither

  private def objectsAt(url: URL): List[RegisteredObject] =
    url.getProtocol match {
      case "file" => inDirectory(Paths.get(url.toURI))
      case "jar"  => inJar(url)
      case _      => Nil
    }

  private def inDirectory(path: Path): List[RegisteredObject] =
    Using.resource(Files.list(path))(_.iterator().asScala.toList.filter(Files.isRegularFile(_)).map(file =>
      objectOf(file.getFileName.toString, Files.readString(file, StandardCharsets.UTF_8))
    ))

  private def inJar(url: URL): List[RegisteredObject] =
    url.openConnection() match {
      case connection: JarURLConnection =>
        connection.setUseCaches(false)
        Using.resource(connection.getJarFile)(entriesOf)
      case _ => Nil
    }

  private def entriesOf(jar: JarFile): List[RegisteredObject] = {
    val prefix = s"$directory/"
    jar.entries().asScala.toList.filter(entry => !entry.isDirectory && entry.getName.startsWith(prefix)).map(entry =>
      objectOf(
        entry.getName.stripPrefix(prefix),
        Using.resource(jar.getInputStream(entry))(stream => String(stream.readAllBytes(), StandardCharsets.UTF_8))
      )
    )
  }

  private def objectOf(binaryName: String, content: String): RegisteredObject =
    RegisteredObject(binaryName, Option(content.trim).filter(_.nonEmpty))
}
