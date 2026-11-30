package dev.coilix.web
package bare

import dev.coilix.annotation.Controller

/** A controller of no endpoint trait. */
@Controller
final class BareController extends Runnable {
  override def run(): Unit = ()
}
