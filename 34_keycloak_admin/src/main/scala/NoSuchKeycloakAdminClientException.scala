package dev.coilix.keycloak.admin

import dev.coilix.common.CoilixException

/** Thrown when the application asks for an Admin API client that `coilix.keycloak.admin.clients` does not define. */
class NoSuchKeycloakAdminClientException(name: String, known: List[String])
    extends CoilixException(
      s"No Keycloak admin client $name in coilix.keycloak.admin.clients; defined: ${
          if (known.isEmpty) "none" else known.mkString(", ")
        }"
    )
