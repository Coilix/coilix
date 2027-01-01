package dev.coilix.concurrency

/**
 * Settings of the compute pool behind the default `taskExecutor` bean, read from `coilix.concurrency.compute`.
 *
 * ```yaml
 * coilix.concurrency.compute:
 *   threads: 8
 * ```
 *
 * @param threads
 *   the number of platform threads, by default the number of processors available to the JVM, which in a container is its CPU
 *   limit
 */
final case class ComputeSettings(threads: Int = Runtime.getRuntime.availableProcessors)
