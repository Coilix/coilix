package dev.coilix.cqrs
package shop

abstract class ShopCreate[S <: Record](using StateType[Record, S])
    extends CreateCommand[String, Record, S, ShopOutcome, CommandFailure, ShopReader]
