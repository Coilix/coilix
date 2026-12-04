package dev.coilix.cluster

import dev.coilix.annotation.Registered
import dev.coilix.common.i18n.MessageCatalog
import dev.coilix.common.i18n.MessageTemplate

/** The messages of [[dev.coilix.cluster.ClusterError]], with keys under `coilix.cluster`. */
@Registered
object ClusterMessages extends MessageCatalog("coilix.cluster") {

  /** The message of [[dev.coilix.cluster.ClusterError.Unreachable]]. */
  val unreachable: MessageTemplate[ClusterError.Unreachable] =
    MessageTemplate[ClusterError.Unreachable]("Replica %s cannot be reached: %s")(_.member.index.toString, _.reason)

  /** The message of [[dev.coilix.cluster.ClusterError.Timeout]]. */
  val timeout: MessageTemplate[ClusterError.Timeout] =
    MessageTemplate[ClusterError.Timeout]("Replica %s did not answer within %s")(_.member.index.toString, _.after.toString)

  /** The message of [[dev.coilix.cluster.ClusterError.NoHandler]]. */
  val noHandler: MessageTemplate[ClusterError.NoHandler] =
    MessageTemplate[ClusterError.NoHandler]("Replica %s has no handler of %s")(_.member.index.toString, _.endpoint)

  /** The message of [[dev.coilix.cluster.ClusterError.HandlerFailed]]. */
  val handlerFailed: MessageTemplate[ClusterError.HandlerFailed] =
    MessageTemplate[ClusterError.HandlerFailed]("The handler of %s on replica %s failed: %s")(
      _.endpoint,
      _.member.index.toString,
      _.failure
    )

  /** The message of [[dev.coilix.cluster.ClusterError.InvalidMessage]]. */
  val invalidMessage: MessageTemplate[ClusterError.InvalidMessage] =
    MessageTemplate[ClusterError.InvalidMessage]("A message of %s with replica %s is invalid: %s")(
      _.endpoint,
      _.member.index.toString,
      _.reason
    )
}
