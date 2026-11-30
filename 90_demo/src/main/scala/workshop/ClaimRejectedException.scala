package dev.coilix.demo
package workshop

import dev.coilix.common.CoilixException

/** The manufacturer does not cover the fault of a [[dev.coilix.demo.workshop.WarrantyClaim]]. */
final class ClaimRejectedException(claim: WarrantyClaim, reason: String)
    extends CoilixException(s"Claim ${claim.id} is rejected: $reason")
