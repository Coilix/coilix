package dev.coilix.elasticsearch

/** Whether a request reads or writes, which decides the places of the cluster it waits for. */
enum RequestKind(val label: String) {

  /** A request that only reads, such as a get or a search. */
  case Read extends RequestKind("read")

  /** A request that changes documents or indexes. */
  case Write extends RequestKind("write")
}
