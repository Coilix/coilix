package com.example
package entities

import dev.coilix.annotation.Registered
import dev.coilix.entity.Sequence
import dev.coilix.entity.SequenceScopeKind

@Registered
object OrderNumbers extends Sequence(SequenceScopeKind.PerTenant)
