package dev.coilix.elasticsearch.testkit
package garden

import dev.coilix.annotation.Registered
import dev.coilix.entity.Sequence
import dev.coilix.entity.SequenceScopeKind

@Registered
object PlantNumbers extends Sequence(SequenceScopeKind.Global)
