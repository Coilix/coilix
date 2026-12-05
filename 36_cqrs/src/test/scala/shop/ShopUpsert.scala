package dev.coilix.cqrs
package shop

abstract class ShopUpsert[S <: Record](using StateType[Record, S])
    extends UpsertCommand[String, Record, S, ShopOutcome, CommandFailure, ShopReader]
