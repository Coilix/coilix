package dev.coilix.entity
package garage

import dev.coilix.annotation.Registered

@Registered
object BatchNumbers extends Sequence(SequenceScopeKind.Global)
