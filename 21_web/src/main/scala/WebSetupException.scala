package dev.coilix.web

import dev.coilix.common.CoilixException

/** The endpoints of the application cannot be served, for example two controllers serve the same route; it stops the startup. */
final class WebSetupException(message: String) extends CoilixException(message)
