package dev.coilix.keycloak.admin
package model

import dev.coilix.annotation.EnumName
import dev.coilix.annotation.EnumOther
import dev.coilix.annotation.Enumerated
import dev.coilix.json.JsonObject

/**
 * An action a user must take at the next sign-in, by the alias of its required action provider.
 *
 * The enum is open: a name Keycloak sends that no case has, from a newer version or an extension, is read into `Other` and
 * written back unchanged.
 */
@Enumerated
enum RequiredActionAlias derives JsonObject {
  @EnumName("VERIFY_EMAIL") case VerifyEmail
  @EnumName("UPDATE_PROFILE") case UpdateProfile
  @EnumName("CONFIGURE_TOTP") case ConfigureTotp
  @EnumName("CONFIGURE_RECOVERY_AUTHN_CODES") case ConfigureRecoveryAuthnCodes
  @EnumName("UPDATE_PASSWORD") case UpdatePassword
  @EnumName("TERMS_AND_CONDITIONS") case TermsAndConditions
  @EnumName("VERIFY_PROFILE") case VerifyProfile
  @EnumName("UPDATE_EMAIL") case UpdateEmail
  @EnumName("delete_account") case DeleteAccount
  @EnumName("delete_credential") case DeleteCredential
  @EnumName("webauthn-register") case WebAuthnRegister
  @EnumName("webauthn-register-passwordless") case WebAuthnRegisterPasswordless
  @EnumName("update_user_locale") case UpdateUserLocale
  @EnumName("idp_link") case IdentityProviderLink

  /** A name that no other case has. */
  @EnumOther case Other(name: String)
}
