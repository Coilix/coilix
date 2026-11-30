package dev.coilix.cluster

/** The answer to a [[dev.coilix.cluster.ClusterRequest]] as a [[dev.coilix.cluster.ClusterTransport]] carries it back. */
enum ClusterReply {

  /**
   * The handler answered.
   *
   * @param payload
   *   the response written by the codec of the endpoint
   */
  case Answered(payload: Array[Byte])

  /** The replica has no handler of the endpoint. */
  case NoHandler

  /**
   * The handler failed.
   *
   * @param failure
   *   the class and the message of its error
   */
  case HandlerFailed(failure: String)

  /**
   * The replica could not read the request.
   *
   * @param reason
   *   what the codec saw
   */
  case InvalidRequest(reason: String)

  /**
   * The transport could not deliver the request.
   *
   * @param reason
   *   what the transport saw
   */
  case Unreachable(reason: String)
}
