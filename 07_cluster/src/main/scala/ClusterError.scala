package dev.coilix.cluster

import dev.coilix.common.i18n.Message
import dev.coilix.common.i18n.Translatable
import scala.concurrent.duration.FiniteDuration

/**
 * Why a call to another replica gave no response. In a cluster a partial failure is normal, so the
 * [[dev.coilix.cluster.ClusterClient]] returns these as values: the caller decides whether to retry, skip the replica or fail.
 */
enum ClusterError extends Translatable {

  /**
   * The replica cannot be reached, for example because it is not running or has not started yet.
   *
   * @param member
   *   the replica
   * @param reason
   *   what the transport saw
   */
  case Unreachable(member: Member, reason: String)

  /**
   * The replica did not answer within the limit.
   *
   * @param member
   *   the replica
   * @param after
   *   the limit
   */
  case Timeout(member: Member, after: FiniteDuration)

  /**
   * The replica has no handler of the endpoint.
   *
   * @param member
   *   the replica
   * @param endpoint
   *   the name of the endpoint
   */
  case NoHandler(member: Member, endpoint: String)

  /**
   * The handler of the replica failed.
   *
   * @param member
   *   the replica
   * @param endpoint
   *   the name of the endpoint
   * @param failure
   *   the class and the message of the error of the handler
   */
  case HandlerFailed(member: Member, endpoint: String, failure: String)

  /**
   * A request or a response could not be read, for example because a field changed its type or a required message is missing.
   *
   * @param member
   *   the replica
   * @param endpoint
   *   the name of the endpoint
   * @param reason
   *   what the codec saw
   */
  case InvalidMessage(member: Member, endpoint: String, reason: String)

  /** The replica the call went to. */
  def member: Member

  /** The message of this error from [[dev.coilix.cluster.ClusterMessages]]; its English text is the [[message]]. */
  override def text: Message =
    this match {
      case error: Unreachable    => ClusterMessages.unreachable(error)
      case error: Timeout        => ClusterMessages.timeout(error)
      case error: NoHandler      => ClusterMessages.noHandler(error)
      case error: HandlerFailed  => ClusterMessages.handlerFailed(error)
      case error: InvalidMessage => ClusterMessages.invalidMessage(error)
    }

  /** The description of this error: the English text of its message. */
  def message: String = text.default
}
