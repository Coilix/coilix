package dev.coilix.keycloak.admin
package model

import dev.coilix.annotation.EnumName
import dev.coilix.annotation.Enumerated

/**
 * The format of a key store or key file. Downloads take `Jks`, `Pkcs12` and `Bcfks`; uploads take all of them.
 */
@Enumerated
enum KeyStoreFormat {
  @EnumName("JKS") case Jks
  @EnumName("PKCS12") case Pkcs12
  @EnumName("BCFKS") case Bcfks
  @EnumName("Certificate PEM") case CertificatePem
  @EnumName("Public Key PEM") case PublicKeyPem
  @EnumName("JSON Web Key Set") case JsonWebKeySet

  /** The name Keycloak uses for this format. */
  def label: String = this match {
    case Jks            => "JKS"
    case Pkcs12         => "PKCS12"
    case Bcfks          => "BCFKS"
    case CertificatePem => "Certificate PEM"
    case PublicKeyPem   => "Public Key PEM"
    case JsonWebKeySet  => "JSON Web Key Set"
  }
}
