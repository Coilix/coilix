package dev.coilix.entity
package garage

import dev.coilix.annotation.Registered

@Registered
object PlateNumbers extends Sequence(SequenceScopeKind.PerOrganization, blockSize = 50)
