package dev.coilix.demo
package workshop

/** Why a service job cannot be closed. */
enum ServiceJobError {

  /** No open job has the name. */
  case Unknown(job: String)
}
