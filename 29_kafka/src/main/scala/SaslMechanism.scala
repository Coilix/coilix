package dev.coilix.kafka

import dev.coilix.annotation.EnumName
import dev.coilix.annotation.EnumOther
import dev.coilix.annotation.Enumerated

/**
 * How a Kafka client signs in with SASL (`sasl.mechanism`), named as in Kafka regardless of letter case. The enum is open: a
 * mechanism of a plugin, such as `AWS_MSK_IAM`, is read into `Other` and passed to Kafka unchanged.
 */
@Enumerated(ignoreCase = true)
enum SaslMechanism(val kafkaName: String) {

  /** A user name and password sent as they are, so only over TLS. */
  @EnumName("PLAIN") case Plain extends SaslMechanism("PLAIN")

  /** A salted challenge with SHA-256. */
  @EnumName("SCRAM-SHA-256") case ScramSha256 extends SaslMechanism("SCRAM-SHA-256")

  /** A salted challenge with SHA-512. */
  @EnumName("SCRAM-SHA-512") case ScramSha512 extends SaslMechanism("SCRAM-SHA-512")

  /** An OAuth 2 bearer token. */
  @EnumName("OAUTHBEARER") case OAuthBearer extends SaslMechanism("OAUTHBEARER")

  /** Kerberos. */
  @EnumName("GSSAPI") case Gssapi extends SaslMechanism("GSSAPI")

  /** A mechanism that no other case names. */
  @EnumOther case Other(name: String) extends SaslMechanism(name)
}
