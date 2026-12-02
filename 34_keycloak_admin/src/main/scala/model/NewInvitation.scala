package dev.coilix.keycloak.admin
package model

/** A person to invite to an organization by e-mail, who has no account yet. */
case class NewInvitation(email: String, firstName: Option[String] = None, lastName: Option[String] = None)
