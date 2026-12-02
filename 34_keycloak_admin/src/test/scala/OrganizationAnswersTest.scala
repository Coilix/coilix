package dev.coilix.keycloak.admin

import cats.effect.IO
import dev.coilix.common.EitherIO
import dev.coilix.keycloak.admin.model.GroupId
import dev.coilix.keycloak.admin.model.InvitationStatus
import dev.coilix.keycloak.admin.model.MembershipType
import dev.coilix.keycloak.admin.model.NewGroup
import dev.coilix.keycloak.admin.model.NewOrganization
import dev.coilix.keycloak.admin.model.OrganizationDomain
import dev.coilix.keycloak.admin.model.OrganizationId
import dev.coilix.keycloak.admin.model.OrganizationLink
import dev.coilix.keycloak.admin.model.UserId
import munit.CatsEffectSuite
import org.http4s.Status

/** Reads the organizations of a realm as Keycloak 26 answers them. */
final class OrganizationAnswersTest extends CatsEffectSuite {

  private val acme = OrganizationId("acme")

  private def answered[A](body: String)(call: OrganizationsApi => EitherIO[KeycloakError, A]): IO[Either[KeycloakError, A]] =
    FakeKeycloak.of { case _ => FakeKeycloak.json(Status.Ok, body) }.flatMap(_.admin.flatMap(admin =>
      call(admin.realm("shop").organizations).value
    ))

  test("creates an organization and an organization group with the ids from Location") {
    FakeKeycloak.of {
      case call if call.path.endsWith("/organizations")      =>
        FakeKeycloak.created(s"${FakeKeycloak.base}/admin/realms/shop/organizations/o1")
      case call if call.path.endsWith("/groups")             =>
        FakeKeycloak.created(s"${FakeKeycloak.base}/admin/realms/shop/organizations/acme/groups/g1")
      case call if call.path.endsWith("/groups/g1/children") =>
        FakeKeycloak.created(s"${FakeKeycloak.base}/admin/realms/shop/organizations/acme/groups/g1/children/g2")
    }.flatMap(_.admin.flatMap { admin =>
      val organizations = admin.realm("shop").organizations
      (for {
        created <- organizations.create(NewOrganization("Acme", List(OrganizationDomain("acme.example"))))
        group   <- organizations.groups(acme).create(NewGroup("engineering"))
        child   <- organizations.groups(acme).createChild(group, NewGroup("backend"))
      } yield (created, group, child)).value
    }).map(found => assertEquals(found, Right((OrganizationId("o1"), GroupId("g1"), GroupId("g2")))))
  }

  test("reads an organization with its attributes and domains") {
    val body =
      """{"id":"acme","name":"Acme","alias":"acme","enabled":true,"attributes":{"tier":["gold"]},
        |"domains":[{"name":"acme.example","verified":true,"identityProviderAlias":"acme-sso","autoRedirect":true}]}""".stripMargin
    answered(body)(_.get(acme)).map { found =>
      assertEquals(
        found.map(organization => (organization.alias, organization.attributes, organization.domains)),
        Right((Some("acme"), Map("tier" -> List("gold")), List(OrganizationDomain("acme.example", true, Some("acme-sso"), true))))
      )
    }
  }

  test("reads the members of an organization with their membership type") {
    val body =
      """[{"id":"u1","username":"ann","email":"ann@acme.example","emailVerified":false,"enabled":true,"createdTimestamp":1796217854855,
        |"membershipType":"MANAGED"},{"id":"u2","username":"bob","enabled":true,"membershipType":"UNMANAGED"}]""".stripMargin
    answered(body)(_.members(acme).list()).map { found =>
      assertEquals(
        found.map(_.map(member => (member.id, member.membershipType))),
        Right(List(UserId("u1") -> MembershipType.Managed, UserId("u2") -> MembershipType.Unmanaged))
      )
    }
  }

  test("reads an invitation with its dates and status") {
    val body =
      """{"id":"i1","organizationId":"acme","email":"bob@acme.example","firstName":"Bob","sentDate":1796217854,"expiresAt":1796304254,
        |"status":"EXPIRED","inviteLink":"https://login.example/invite"}""".stripMargin
    answered(body)(_.invitations(acme).get("i1")).map { found =>
      assertEquals(
        found.map(invitation => (invitation.organizationId, invitation.firstName, invitation.expiresAt, invitation.status)),
        Right((acme, Some("Bob"), Some(1796304254L), InvitationStatus.Expired))
      )
    }
  }

  test("reads a linked identity provider with the organizations it serves") {
    val body =
      """{"alias":"acme-sso","providerId":"oidc","enabled":true,"organizationLinks":[{"organizationId":"acme","autoMembership":true,
        |"membershipType":"MANAGED"}],"config":{"clientId":"x"}}""".stripMargin
    answered(body)(_.identityProviders(acme).get("acme-sso")).map { found =>
      assertEquals(
        found.map(_.organizationLinks),
        Right(List(OrganizationLink(Some(acme), autoMembership = true, Some(MembershipType.Managed))))
      )
    }
  }

  test("reads the number of organizations and of members") {
    answered("3")(api => api.count().flatMap(organizations => api.members(acme).count.map(organizations -> _))).map(found =>
      assertEquals(found, Right(3L -> 3L))
    )
  }
}
