package dev.coilix.processing

import dev.coilix.common.CoilixException

/**
 * Ends the work of a [[dev.coilix.processing.StatelessProcessor]] when the shard stops while an element waits for a retry or a
 * pause, so the element is not acknowledged and the worker ends like on the end of its source.
 */
private[processing] final class ElementInterruptedException(shard: Shard)
    extends CoilixException(s"Shard $shard stopped while an element waited for another attempt")
