package dev.coilix.entity

import dev.coilix.annotation.Registered
import dev.coilix.common.registry.Registry

/** The registry of sequences: every [[dev.coilix.entity.Sequence]] annotated with `@Registered`, named in kebab case. */
@Registered
object RegisteredSequences extends Registry[Sequence](Sequence.keys)
