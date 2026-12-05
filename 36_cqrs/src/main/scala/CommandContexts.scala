package dev.coilix.cqrs

/**
 * The contexts of the application for one run of a command.
 *
 * @param full
 *   the context of the [[dev.coilix.cqrs.OutcomeEffects]], which may write
 * @param readOnly
 *   the context of the command and of the stations before the saving, which only reads
 */
case class CommandContexts[Ctx, RCtx](full: Ctx, readOnly: RCtx)
