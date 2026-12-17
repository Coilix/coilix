package dev.coilix.keycloak

import cats.effect.IO
import cats.effect.Resource
import com.nimbusds.jose.util.JSONObjectUtils
import dasniko.testcontainers.keycloak.KeycloakContainer
import dev.coilix.context.ApplicationContext
import dev.coilix.security.AuthenticationError
import dev.coilix.security.Authenticator
import dev.coilix.security.BearerToken
import dev.coilix.security.Credentials
import dev.coilix.security.Principal
import dev.coilix.testkit.CoilixIOSuite
import dev.coilix.testkit.CoilixIOTestSetup.*
import dev.coilix.testkit.CoilixTestSetup
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import munit.CatsEffectSuite
import org.keycloak.admin.client.Keycloak
import org.keycloak.representations.idm.ClientRepresentation
import org.keycloak.representations.idm.CredentialRepresentation
import org.keycloak.representations.idm.ProtocolMapperRepresentation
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
    annToken(container).flatMap(token => bean[Authenticator].authenticate(BearerToken(token)).value)

  private def lightweightToken(container: KeycloakContainer): IO[String] =
    IO.blocking(HttpClient.newHttpClient()).flatMap { http =>
      val form    = "grant_type=password&client_id=light-ui&username=ann&password=ann-secret"
      val request = HttpRequest
        .newBuilder(URI.create(s"${issuer(container, "shop")}/protocol/openid-connect/token"))
        .header("Content-Type", "application/x-www-form-urlencoded")
        .POST(HttpRequest.BodyPublishers.ofString(form))
        .build
      IO.blocking(http.send(request, HttpResponse.BodyHandlers.ofString()))
        .map(response => JSONObjectUtils.parse(response.body).get("access_token").toString)
    }

  private def introspecting(container: KeycloakContainer): CoilixTestSetup =
    setup(
      "coilix.keycloak.realms.shop.issuer"                      -> issuer(container, "shop"),
      "coilix.keycloak.realms.shop.audience"                    -> "orders-api",
      "coilix.keycloak.realms.shop.introspection.client-id"     -> "orders-api",
      "coilix.keycloak.realms.shop.introspection.client-secret" -> "api-secret"
    )

  private def signOut(container: KeycloakContainer): IO[Unit] =
    Resource.fromAutoCloseable(IO.blocking(container.getKeycloakAdminClient)).use(admin =>
      IO.blocking {
        val users = admin.realm("shop").users
        users.search("ann").asScala.foreach(user => users.get(user.getId).logout())
      }
    )

  test("accepts a lightweight token of Keycloak with the roles and audience read by token introspection") {
    val container = running
    introspecting(container).useIO {
      lightweightToken(container).flatMap { token =>
        bean[Authenticator].authenticate(BearerToken(token)).value.map { principal =>
          assert(!token.contains("ann"), "the token is not lightweight")
          assertEquals(principal.map(p => (p.name, p.attributes.get("email"))), Right(("ann", Some("ann@example.com"))))
          assert(principal.exists(_.roles.contains("clerk")), principal.toString)
        }
      }
    }
  }

  test("refuses a lightweight token without introspection and one whose session ended") {
    val container = running
    for {
      plain <- setup("coilix.keycloak.realms.shop.issuer" -> issuer(container, "shop")).useIO {
                 lightweightToken(container).flatMap(token => bean[Authenticator].authenticate(BearerToken(token)).value)
               }
      ended <- introspecting(container).useIO {
                 lightweightToken(container).flatTap(_ => signOut(container)).flatMap(token =>
                   bean[Authenticator].authenticate(BearerToken(token)).value
                 )
               }
    } yield {
      assertEquals(
        plain,
        Left(AuthenticationError.InvalidCredentials(
          "the token has no subject; set introspection for its realm to accept lightweight access tokens"
        ))
      )
      assertEquals(ended, Left(AuthenticationError.InvalidCredentials("the token is not active")))
    }
  }

  test("accepts a token of Keycloak with the keys read from the certificates endpoint of the realm") {
    val container = running
    setup("coilix.keycloak.realms.shop.issuer" -> issuer(container, "shop")).useIO {
      authenticated(container).map { principal =>
        assertEquals(
          principal.map(p => (p.name, p.attributes.get("realm"), p.attributes.get("azp"), p.attributes.get("email"))),
          Right(("ann", Some("shop"), Some("shop-ui"), Some("ann@example.com")))
        )
        assert(principal.exists(_.roles.contains("clerk")), principal.toString)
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
    realm.setClients(List(client, lightClient, ordersApi).asJava)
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

  private def lightClient: ClientRepresentation = {
    val client   = ClientRepresentation()
    val audience = ProtocolMapperRepresentation()
    audience.setName("orders-audience")
    audience.setProtocol("openid-connect")
    audience.setProtocolMapper("oidc-audience-mapper")
    audience.setConfig(Map(
      "included.client.audience"  -> "orders-api",
      "access.token.claim"        -> "true",
      "introspection.token.claim" -> "true"
    ).asJava)
    client.setClientId("light-ui")
    client.setPublicClient(true)
    client.setDirectAccessGrantsEnabled(true)
    client.setAttributes(Map("client.use.lightweight.access.token.enabled" -> "true").asJava)
    client.setProtocolMappers(List(audience).asJava)
    client
  }

  private def ordersApi: ClientRepresentation = {
    val client = ClientRepresentation()
    client.setClientId("orders-api")
    client.setPublicClient(false)
    client.setSecret("api-secret")
    client.setStandardFlowEnabled(false)
    client
  }

  private def roles: RolesRepresentation = {
    val roles = RolesRepresentation()
    roles.setRealm(List(RoleRepresentation("clerk", "Serves the counter", false)).asJava)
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
