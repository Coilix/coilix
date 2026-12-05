package dev.coilix.cqrs
package shop

abstract class ShopDelete[S <: Record](using StateType[Record, S])
    extends DeleteCommand[String, Record, S, ShopOutcome, CommandFailure, ShopReader]
