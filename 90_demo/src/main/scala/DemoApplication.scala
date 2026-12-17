package dev.coilix.demo

import dev.coilix.annotation.CoilixApplication
import dev.coilix.boot.CoilixIOApp

/**
 * Entry point of the demo: a car workshop where mechanics get signed, short-lived tokens to diagnose and code vehicles.
 *
 * Run it with `sbt demo/run`. Add `--mechanic=M-003` to work as an apprentice, `--vin=TMBJJ7NE8J0000002` to inspect the
 * other vehicle, or any `--key=value` option to override the configuration in `application.yaml`.
 *
 * Only the `access`, `records`, `vehicle` and `workshop` packages are scanned. The `diagnostics` package is an optional module added
 * through the registry of modules, and `--workshop.telematics.enabled=true` turns on the telematics uplink.
 *
 * The `records` package keeps vehicles, service orders and faults in Elasticsearch. Its beans exist only when a cluster is
 * configured: `--coilix.profiles.active=elasticsearch` takes the one on `http://localhost:9200`.
 *
 * The workshop is a `CoilixIOApp`: its context lives in the main fiber of cats-effect, whose runtime is the `ioRuntime` bean.
 * It serves its HTTP endpoints on port 8080 and its health on port 8081 and runs until it is stopped, with Ctrl+C or a
 * termination signal, like a server; `--coilix.cats-effect.exit-after-runners=true` closes it after the shift instead.
 */
@CoilixApplication(scanBasePackages =
  Array("dev.coilix.demo.access", "dev.coilix.demo.records", "dev.coilix.demo.vehicle", "dev.coilix.demo.workshop")
)
object DemoApplication extends CoilixIOApp
