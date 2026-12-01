package dev.coilix.keycloak

import cats.effect.IO
import cats.syntax.all.*
import com.nimbusds.jose.jwk.JWKSet
import java.io.FileNotFoundException
import java.net.URI
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Paths
import org.http4s.Uri
import org.http4s.client.Client

/**
 * The default [[dev.coilix.keycloak.JwksSource]]: reads the key set from the `jwks-uri` of the realm, over HTTP with `client`
 * for `http:` and `https:`, from the classpath for `classpath:` and from a file for `file:`.
 */
case class UriJwksSource(client: Client[IO]) extends JwksSource {

  override def load(realm: KeycloakRealm): IO[JWKSet] =
    text(realm.jwksUri).flatMap(json => IO(JWKSet.parse(json)))

  private def text(location: String): IO[String] =
    if (location.startsWith(UriJwksSource.ClasspathScheme)) resource(location.drop(UriJwksSource.ClasspathScheme.length))
    else if (location.startsWith("file:")) IO.blocking(Files.readString(Paths.get(URI.create(location)), StandardCharsets.UTF_8))
    else Uri.fromString(location).liftTo[IO].flatMap(client.expect[String](_))

  private def resource(name: String): IO[String] =
    IO.blocking(Option(classOf[UriJwksSource].getClassLoader.getResourceAsStream(name.stripPrefix("/")))).flatMap {
      case Some(stream) =>
        IO.blocking(new String(stream.readAllBytes(), StandardCharsets.UTF_8)).guarantee(IO.blocking(stream.close()))
      case None         => IO.raiseError(FileNotFoundException(s"No classpath resource $name"))
    }
}

/** The schemes of [[dev.coilix.keycloak.UriJwksSource]]. */
object UriJwksSource {

  /** The prefix of a `jwks-uri` read from the classpath. */
  val ClasspathScheme: String = "classpath:"
}
