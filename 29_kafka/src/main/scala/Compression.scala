package dev.coilix.kafka

import dev.coilix.annotation.EnumName
import dev.coilix.annotation.Enumerated

/** The compression of the batches a producer sends (`compression.type`). */
@Enumerated(ignoreCase = true)
enum Compression(val kafkaName: String) {

  /** Without compression. */
  @EnumName("none") case Uncompressed extends Compression("none")

  /** gzip: small batches, more CPU. */
  @EnumName("gzip") case Gzip extends Compression("gzip")

  /** Snappy: fast, larger batches. */
  @EnumName("snappy") case Snappy extends Compression("snappy")

  /** LZ4: fast, with a good ratio. */
  @EnumName("lz4") case Lz4 extends Compression("lz4")

  /** Zstandard: the best ratio at a moderate cost. */
  @EnumName("zstd") case Zstd extends Compression("zstd")
}
