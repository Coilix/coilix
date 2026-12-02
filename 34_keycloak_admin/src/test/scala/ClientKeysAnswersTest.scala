package dev.coilix.keycloak.admin

import cats.effect.IO
import dev.coilix.config.valuetype.Secret
import dev.coilix.keycloak.admin.model.ClientUuid
import dev.coilix.keycloak.admin.model.KeyStoreFormat
import dev.coilix.keycloak.admin.model.KeyStoreSettings
import dev.coilix.keycloak.admin.model.KeyUpload
import munit.CatsEffectSuite
import org.http4s.Response
import org.http4s.Status
import scodec.bits.ByteVector

/** Sends key stores and certificates to Keycloak as multipart forms and reads downloaded key stores as bytes. */
final class ClientKeysAnswersTest extends CatsEffectSuite {

  private val orders = ClientUuid("c1")

  private val store = ByteVector(0x30, 0x82, 0x00, 0xff, 0xfe)

  private val certificate = """{"certificate":"MIIC","kid":"k1"}"""

  test("reads a downloaded key store as the bytes Keycloak sent") {
    FakeKeycloak.of { case _ => IO.pure(Response[IO](Status.Ok).withEntity(store)) }.flatMap(_.admin.flatMap(admin =>
      admin.realm("shop").clients.downloadKeyStore(
        orders,
        "jwt.credential",
        KeyStoreSettings(KeyStoreFormat.Pkcs12, "orders", Secret("k"), Secret("s"))
      ).value
    )).map(found => assertEquals(found, Right(store)))
  }

  test("uploads a key store of a client as a multipart form with its passwords and file") {
    val upload =
      KeyUpload(KeyStoreFormat.Jks, ByteVector("store-bytes".getBytes), Some("orders"), Some(Secret("k")), Some(Secret("s")))
    FakeKeycloak.of { case _ => FakeKeycloak.json(Status.Ok, certificate) }.flatMap(fake =>
      fake.admin.flatMap(_.realm("shop").clients.uploadKey(orders, "jwt.credential", upload).value).product(fake.adminRequests)
    ).map { (found, calls) =>
      assertEquals(found.map(_.kid), Right(Some("k1")))
      assertEquals(
        calls.map(call => (call.method, call.path, call.contentType)),
        List((
          "POST",
          "/admin/realms/shop/clients/c1/certificates/jwt.credential/upload",
          Some("multipart/form-data")
        ))
      )
      List("name=\"keystoreFormat\"", "JKS", "name=\"keyAlias\"", "name=\"storePassword\"", "filename=\"upload\"", "store-bytes")
        .foreach(part => assert(calls.head.body.contains(part), s"no $part in ${calls.head.body}"))
    }
  }

  test("uploads only a certificate of an identity provider, leaving out the fields not set") {
    val upload = KeyUpload(KeyStoreFormat.CertificatePem, ByteVector("-----BEGIN CERTIFICATE-----".getBytes))
    FakeKeycloak.of { case _ => FakeKeycloak.json(Status.Ok, certificate) }.flatMap(fake =>
      fake.admin.flatMap(_.realm("shop").identityProviders.uploadCertificate(upload).value).product(fake.adminRequests)
    ).map { (found, calls) =>
      assertEquals(found.map(_.certificate), Right(Some("MIIC")))
      assertEquals(calls.map(_.path), List("/admin/realms/shop/identity-provider/upload-certificate"))
      assert(calls.head.body.contains("Certificate PEM"), calls.head.body)
      assert(!calls.head.body.contains("keyAlias"), calls.head.body)
    }
  }
}
