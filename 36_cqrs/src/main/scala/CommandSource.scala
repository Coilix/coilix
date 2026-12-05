package dev.coilix.cqrs

/** Where a command came from. */
enum CommandSource {

  /** Code of the application called the command bus. */
  case Code

  /** A GraphQL mutation. */
  case GraphQL

  /** A message from Kafka. */
  case Kafka

  /** A command scheduled for later. */
  case Scheduled

  /** The effects of another command sent it. */
  case FollowUp
}
