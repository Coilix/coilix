package dev.coilix.keycloak

import cats.effect.IO
import cats.effect.Resource
import dasniko.testcontainers.keycloak.KeycloakContainer
import dev.coilix.context.ApplicationContext
import dev.coilix.security.AuthenticationError
import dev.coilix.security.Authenticator
import dev.coilix.security.Credentials
import dev.coilix.security.Principal
import dev.coilix.testkit.CoilixIOSuite
import dev.coilix.testkit.CoilixIOTestSetup.*
import dev.coilix.testkit.CoilixTestSetup
import munit.CatsEffectSuite
import org.keycloak.admin.client.Keycloak
import org.keycloak.representations.idm.ClientRepresentation
import org.keycloak.representations.idm.CredentialRepresentation
import org.keycloak.representations.idm.RealmRepresentation
import org.keycloak.representations.idm.RoleRepresentation
import org.keycloak.representations.idm.RolesRepresentation
import org.keycloak.representations.idm.UserRepresentation
import org.testcontainers.DockerClientFactory
import scala.concurrent.duration.Duration
import scala.concurrent.duration.DurationInt
import scala.jdk.CollectionConverters.*

final class KeycloakContainerTest extends CatsEffectSuite with CoilixIOSuite {

  override def munitIOTimeout: Duration = 5.minutes

  private val keycloak = ResourceSuiteLocalFixture(
    "keycloak",
    Resource.eval(IO.blocking(DockerClientFactory.instance.isDockerAvailable)).flatMap { available =>
      if (available)
        Resource.make(IO.blocking(KeycloakContainerTest.started()))(container => IO.blocking(container.stop())).map(Some(_))
      else Resource.pure(None)
    }
  )

  override def munitFixtures: Seq[munit.AnyFixture[?]] = List(keycloak)

  private def running: KeycloakContainer = {
    assume(keycloak().isDefined, "Docker is not available")
    keycloak().fold(throw IllegalStateException("Docker is not available"))(identity)
  }

  private def issuer(container: KeycloakContainer, realm: String): String = s"${container.getAuthServerUrl}/realms/$realm"

  private def setup(properties: (String, String)*): CoilixTestSetup =
    CoilixTestSetup.forPackages("dev.coilix.keycloak.none").withProperties(properties*).withIORuntime(munitIORuntime)

  private def annToken(container: KeycloakContainer): IO[String] =
    Resource
      .fromAutoCloseable(IO.blocking(Keycloak.getInstance(container.getAuthServerUrl, "shop", "ann", "ann-secret", "shop-ui")))
      .use(client => IO.blocking(client.tokenManager.getAccessTokenString))

  private def authenticated(container: KeycloakContainer)(using ApplicationContext): IO[Either[AuthenticationError, Principal]] =
    annToken(container).flatMap(token => bean[Authenticator].authenticate(Credentials.Bearer(token)).value)

  test("accepts a token of Keycloak with the keys read from the certificates endpoint of the realm") {
    val container = running
    setup("coilix.keycloak.realms.shop.issuer" -> issuer(container, "shop")).useIO {
      authenticated(container).map { principal =>
        assertEquals(
          principal.map(p => (p.name, p.attributes.get("realm"), p.attributes.get("azp"), p.attributes.get("email"))),
          Right(("ann", Some("shop"), Some("shop-ui"), Some("ann@example.com")))
        )
        assert(principal.exists(_.realmRoles.contains("clerk")), principal.toString)
      }
    }
  }

  test("refuses a token of Keycloak whose realm is not allowed") {
    val container = running
    setup("coilix.keycloak.realms.staff.issuer" -> issuer(container, "staff")).useIO {
      authenticated(container).map(
        assertEquals(_, Left(AuthenticationError.InvalidCredentials("the token is not issued by an allowed realm")))
      )
    }
  }

  test("refuses a token of Keycloak for another audience") {
    val container = running
    setup(
      "coilix.keycloak.realms.shop.issuer"   -> issuer(container, "shop"),
      "coilix.keycloak.realms.shop.audience" -> "orders"
    ).useIO {
      authenticated(container).map(assertEquals(
        _,
        Left(AuthenticationError.InvalidCredentials("the token is not meant for orders"))
      ))
    }
  }
}

object KeycloakContainerTest {

  val image: String = "quay.io/keycloak/keycloak:26.8.2"

  def started(): KeycloakContainer = {
    val container = KeycloakContainer(image)
    container.start()
    container.getKeycloakAdminClient.realms.create(shop)
    container
  }

  private def shop: RealmRepresentation = {
    val realm = RealmRepresentation()
    realm.setRealm("shop")
    realm.setEnabled(true)
    realm.setClients(List(client).asJava)
    realm.setRoles(roles)
    realm.setUsers(List(ann).asJava)
    realm
  }

  private def client: ClientRepresentation = {
    val client = ClientRepresentation()
    client.setClientId("shop-ui")
    client.setPublicClient(true)
    client.setDirectAccessGrantsEnabled(true)
    client
  }

  private def roles: RolesRepresentation = {
    val roles = RolesRepresentation()
    roles.setRealm(List(RoleRepresentation("clerk", "Serves customers", false)).asJava)
    roles
  }

  private def ann: UserRepresentation = {
    val user = UserRepresentation()
    user.setUsername("ann")
    user.setEmail("ann@example.com")
    user.setFirstName("Ann")
    user.setLastName("Clerk")
    user.setEmailVerified(true)
    user.setEnabled(true)
    user.setCredentials(List(password("ann-secret")).asJava)
    user.setRealmRoles(List("clerk").asJava)
    user
  }

  private def password(value: String): CredentialRepresentation = {
    val password = CredentialRepresentation()
    password.setType(CredentialRepresentation.PASSWORD)
    password.setValue(value)
    password.setTemporary(false)
    password
  }
}
