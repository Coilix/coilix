package dev.coilix.kafka

import dev.coilix.annotation.EnumName
import dev.coilix.annotation.EnumOther
import dev.coilix.annotation.Enumerated

/**
 * The format of a trust store or key store of a Kafka client, regardless of letter case. The enum is open: a type of a
 * security provider, such as `BCFKS`, is read into `Other` and passed to Kafka unchanged.
 */
@Enumerated(ignoreCase = true)
enum StoreType(val kafkaName: String) {

  /** The Java key store. */
  @EnumName("JKS") case Jks extends StoreType("JKS")

  /** PKCS #12, the default of Java. */
  @EnumName("PKCS12") case Pkcs12 extends StoreType("PKCS12")

  /** Certificates and keys in PEM text. */
  @EnumName("PEM") case Pem extends StoreType("PEM")

  /** A type that no other case names. */
  @EnumOther case Other(name: String) extends StoreType(name)
}
