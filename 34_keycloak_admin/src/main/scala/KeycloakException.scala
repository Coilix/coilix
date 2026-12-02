package dev.coilix.keycloak.admin

import dev.coilix.common.CoilixException

/** A failed Admin API call raised as an exception; `error` tells why. */
class KeycloakException(val error: KeycloakError) extends CoilixException(error.message)
