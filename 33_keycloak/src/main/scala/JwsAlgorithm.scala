package dev.coilix.keycloak

import dev.coilix.annotation.EnumName
import dev.coilix.annotation.Enumerated

/**
 * An algorithm that signs tokens with a key pair, named as in JOSE, such as `RS256`, regardless of letter case. Algorithms
 * with a shared secret are not listed, because the keys of a realm that a token is checked with are public.
 */
@Enumerated(ignoreCase = true)
enum JwsAlgorithm(val jwsName: String) {

  /** RSA PKCS #1 v1.5 with SHA-256, the default of Keycloak. */
  @EnumName("RS256") case Rs256 extends JwsAlgorithm("RS256")

  /** RSA PKCS #1 v1.5 with SHA-384. */
  @EnumName("RS384") case Rs384 extends JwsAlgorithm("RS384")

  /** RSA PKCS #1 v1.5 with SHA-512. */
  @EnumName("RS512") case Rs512 extends JwsAlgorithm("RS512")

  /** RSA-PSS with SHA-256. */
  @EnumName("PS256") case Ps256 extends JwsAlgorithm("PS256")

  /** RSA-PSS with SHA-384. */
  @EnumName("PS384") case Ps384 extends JwsAlgorithm("PS384")

  /** RSA-PSS with SHA-512. */
  @EnumName("PS512") case Ps512 extends JwsAlgorithm("PS512")

  /** ECDSA on P-256 with SHA-256. */
  @EnumName("ES256") case Es256 extends JwsAlgorithm("ES256")

  /** ECDSA on P-384 with SHA-384. */
  @EnumName("ES384") case Es384 extends JwsAlgorithm("ES384")

  /** ECDSA on P-521 with SHA-512. */
  @EnumName("ES512") case Es512 extends JwsAlgorithm("ES512")

  /** EdDSA, such as Ed25519. */
  @EnumName("EdDSA") case EdDsa extends JwsAlgorithm("EdDSA")
}
