package dev.coilix.graphql

/** Whether a handle is derived for GraphQL input or output, which decides the handles and types it looks for. */
private[graphql] enum GraphQLDirection {
  case Input
  case Output
}
