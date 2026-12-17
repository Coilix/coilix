package dev.coilix.elasticsearch
package shipping

import dev.coilix.annotation.Registered
import dev.coilix.entity.Sequence
import dev.coilix.entity.SequenceScopeKind

@Registered
object LabelNumbers extends Sequence(SequenceScopeKind.Global, blockSize = 10)
