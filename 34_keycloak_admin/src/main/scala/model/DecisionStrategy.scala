package dev.coilix.keycloak.admin
package model

import dev.coilix.annotation.EnumName
import dev.coilix.annotation.Enumerated

/**
 * How the decisions of several policies make one (`DecisionStrategy`): `Unanimous` needs all to grant, `Affirmative` one,
 * `Consensus` more grants than denials.
 */
@Enumerated
enum DecisionStrategy {
  @EnumName("UNANIMOUS") case Unanimous
  @EnumName("AFFIRMATIVE") case Affirmative
  @EnumName("CONSENSUS") case Consensus
}
