package dev.coilix.processing

import java.net.ConnectException
import java.util.concurrent.TimeoutException
import munit.FunSuite

final class ConfiguredErrorClassifierTest extends FunSuite {

  private val loader = getClass.getClassLoader

  test("classifies timeouts and refused connections as transient by default, also as causes") {
    val classifier = ErrorClassifier.default
    assertEquals(classifier.classify(TimeoutException("slow")), ErrorClass.Transient)
    assertEquals(classifier.classify(IllegalStateException("wrapped", ConnectException("refused"))), ErrorClass.Transient)
    assertEquals(classifier.classify(IllegalArgumentException("bad")), ErrorClass.Unclassified)
  }

  test("checks the permanent types before the transient ones") {
    val classifier = ConfiguredErrorClassifier
      .from(ErrorClassSettings(List("java.lang.RuntimeException"), List("java.lang.IllegalArgumentException")), loader)
      .fold(fail(_), identity)
    assertEquals(classifier.classify(NumberFormatException("x")), ErrorClass.Permanent)
    assertEquals(classifier.classify(IllegalStateException("x")), ErrorClass.Transient)
  }

  test("rejects names that are not exception classes") {
    assertEquals(
      ConfiguredErrorClassifier.from(ErrorClassSettings(permanent = List("java.lang.String")), loader),
      Left("coilix.processors.error-classes.permanent: java.lang.String is not an exception class")
    )
    assertEquals(
      ConfiguredErrorClassifier.from(ErrorClassSettings(transient = List("com.example.Gone")), loader),
      Left("coilix.processors.error-classes.transient: no exception class com.example.Gone")
    )
  }

  test("reads error class names ignoring case") {
    assertEquals(ErrorClass.named("Transient"), Some(ErrorClass.Transient))
    assertEquals(ErrorClass.named("rare"), None)
  }
}
