package dev.coilix.keycloak

import cats.effect.IO
import cats.effect.Ref
import cats.syntax.all.*
import com.nimbusds.jose.jwk.JWKSet

final case class CountingJwksSource(delegate: Ref[IO, JwksSource], loads: Ref[IO, Int]) extends JwksSource {

  override def load(realm: KeycloakRealm): IO[JWKSet] =
    loads.update(_ + 1) *> delegate.get.flatMap(_.load(realm))

  def replace(source: JwksSource): IO[Unit] = delegate.set(source)
}

object CountingJwksSource {

  def of(source: JwksSource): IO[CountingJwksSource] =
    (Ref.of[IO, JwksSource](source), Ref.of[IO, Int](0)).mapN(CountingJwksSource(_, _))
}
