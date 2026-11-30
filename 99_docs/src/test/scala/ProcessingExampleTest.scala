package com.example

import com.example.processing.InvalidPaymentException
import com.example.processing.LedgerBusyException
import com.example.processing.ShopProcessor
import dev.coilix.config.ConfigError.orThrow
import dev.coilix.config.Environment
import dev.coilix.config.TypesafeConfigTree
import dev.coilix.config.YamlConfigFormat
import dev.coilix.processing.Backoff
import dev.coilix.processing.ConfiguredErrorClassifier
import dev.coilix.processing.ErrorClass
import dev.coilix.processing.FailureDecision
import dev.coilix.processing.FailureHandling
import dev.coilix.processing.FailureStage
import dev.coilix.processing.PoisonRule
import dev.coilix.processing.ProcessingSettings
import dev.coilix.processing.ProcessorSettings
import java.nio.file.Paths
import scala.concurrent.duration.DurationInt

class ProcessingExampleTest extends munit.FunSuite {

  private val resources = Paths.get(sys.props.getOrElse("coilix.docs.resources", "99_docs/examples/next/resources"))

  test("the guide configuration sets the shards, the assignment and the restart policy") {
    val url      = resources.resolve("guides/processing/application.yaml").toUri.toURL
    val settings = ProcessingSettings.from(Environment.of(TypesafeConfigTree(YamlConfigFormat().parse(url).orThrow)))
    val invoices = settings.of(ShopProcessor.InvoiceExport).resolve(
      "invoice-export",
      defaultShards = 2,
      defaultSlots  = ProcessorSettings.defaultSlots,
      replicaCount  = 3
    ).fold(
      error => fail(error.message),
      identity
    )
    val watch    = settings.of(ShopProcessor.OrderWatch).resolve(
      "order-watch",
      defaultShards = 1,
      defaultSlots  = ProcessorSettings.defaultSlots,
      replicaCount  = 3
    ).fold(
      error => fail(error.message),
      identity
    )
    assertEquals(settings.shutdownTimeout, 20.seconds)
    assertEquals(
      (invoices.shardCount, invoices.policy.restart.maxAttempts, invoices.policy.restart.backoff.initial),
      (4, 5, 2.seconds)
    )
    assertEquals(watch.assignment.shardsOf(0, 1, 3), List(0))
  }

  test("the guide configuration classifies the busy ledger as transient and replaces the rules of the payment booking") {
    val url        = resources.resolve("guides/processing/application.yaml").toUri.toURL
    val settings   = ProcessingSettings.from(Environment.of(TypesafeConfigTree(YamlConfigFormat().parse(url).orThrow)))
    val loader     = getClass.getClassLoader
    val classifier = ConfiguredErrorClassifier.from(settings.errorClasses, loader).fold(fail(_), identity)
    val handling   = settings
      .of(ShopProcessor.PaymentBooking)
      .failures
      .applyTo(FailureHandling.default, loader)
      .fold(problems => fail(problems.mkString("; ")), identity)
    val busy       = LedgerBusyException()
    assertEquals(classifier.classify(busy), ErrorClass.Transient)
    assertEquals(
      handling.decide(busy, FailureStage.Process, 1, ErrorClass.Transient),
      FailureDecision.Retry(Backoff(), 5, FailureDecision.Pause(1.minute))
    )
    assertEquals(handling.decide(InvalidPaymentException("payment-2"), FailureStage.Process, 1), FailureDecision.DeadLetter)
    assertEquals(handling.poison, Some(PoisonRule(3, FailureDecision.Stop)))
  }
}
