package dev.coilix.cqrs
package shop

abstract class ShopUpdate[S <: Record](using StateType[Record, S])
    extends UpdateCommand[String, Record, S, ShopOutcome, CommandFailure, ShopReader]
