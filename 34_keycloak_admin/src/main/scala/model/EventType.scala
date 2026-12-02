package dev.coilix.keycloak.admin
package model

import dev.coilix.annotation.EnumName
import dev.coilix.annotation.EnumOther
import dev.coilix.annotation.Enumerated
import dev.coilix.json.JsonObject

/**
 * What happened to a user or client, as an event of a realm records it (`EventType`); a failure has a name
 * ending in `_ERROR`.
 *
 * The enum is open: a name Keycloak sends that no case has, from a newer version or an extension, is read into `Other` and
 * written back unchanged.
 */
@Enumerated
enum EventType derives JsonObject {
  @EnumName("LOGIN") case Login
  @EnumName("LOGIN_ERROR") case LoginError
  @EnumName("REGISTER") case Register
  @EnumName("REGISTER_ERROR") case RegisterError
  @EnumName("LOGOUT") case Logout
  @EnumName("LOGOUT_ERROR") case LogoutError
  @EnumName("CODE_TO_TOKEN") case CodeToToken
  @EnumName("CODE_TO_TOKEN_ERROR") case CodeToTokenError
  @EnumName("CLIENT_LOGIN") case ClientLogin
  @EnumName("CLIENT_LOGIN_ERROR") case ClientLoginError
  @EnumName("REFRESH_TOKEN") case RefreshToken
  @EnumName("REFRESH_TOKEN_ERROR") case RefreshTokenError
  @EnumName("VALIDATE_ACCESS_TOKEN") case ValidateAccessToken
  @EnumName("VALIDATE_ACCESS_TOKEN_ERROR") case ValidateAccessTokenError
  @EnumName("INTROSPECT_TOKEN") case IntrospectToken
  @EnumName("INTROSPECT_TOKEN_ERROR") case IntrospectTokenError
  @EnumName("FEDERATED_IDENTITY_LINK") case FederatedIdentityLink
  @EnumName("FEDERATED_IDENTITY_LINK_ERROR") case FederatedIdentityLinkError
  @EnumName("REMOVE_FEDERATED_IDENTITY") case RemoveFederatedIdentity
  @EnumName("REMOVE_FEDERATED_IDENTITY_ERROR") case RemoveFederatedIdentityError
  @EnumName("UPDATE_EMAIL") case UpdateEmail
  @EnumName("UPDATE_EMAIL_ERROR") case UpdateEmailError
  @EnumName("UPDATE_PROFILE") case UpdateProfile
  @EnumName("UPDATE_PROFILE_ERROR") case UpdateProfileError
  @EnumName("UPDATE_PASSWORD") case UpdatePassword
  @EnumName("UPDATE_PASSWORD_ERROR") case UpdatePasswordError
  @EnumName("UPDATE_TOTP") case UpdateTotp
  @EnumName("UPDATE_TOTP_ERROR") case UpdateTotpError
  @EnumName("VERIFY_EMAIL") case VerifyEmail
  @EnumName("VERIFY_EMAIL_ERROR") case VerifyEmailError
  @EnumName("VERIFY_PROFILE") case VerifyProfile
  @EnumName("VERIFY_PROFILE_ERROR") case VerifyProfileError
  @EnumName("REMOVE_TOTP") case RemoveTotp
  @EnumName("REMOVE_TOTP_ERROR") case RemoveTotpError
  @EnumName("GRANT_CONSENT") case GrantConsent
  @EnumName("GRANT_CONSENT_ERROR") case GrantConsentError
  @EnumName("UPDATE_CONSENT") case UpdateConsent
  @EnumName("UPDATE_CONSENT_ERROR") case UpdateConsentError
  @EnumName("REVOKE_GRANT") case RevokeGrant
  @EnumName("REVOKE_GRANT_ERROR") case RevokeGrantError
  @EnumName("SEND_VERIFY_EMAIL") case SendVerifyEmail
  @EnumName("SEND_VERIFY_EMAIL_ERROR") case SendVerifyEmailError
  @EnumName("SEND_RESET_PASSWORD") case SendResetPassword
  @EnumName("SEND_RESET_PASSWORD_ERROR") case SendResetPasswordError
  @EnumName("SEND_IDENTITY_PROVIDER_LINK") case SendIdentityProviderLink
  @EnumName("SEND_IDENTITY_PROVIDER_LINK_ERROR") case SendIdentityProviderLinkError
  @EnumName("RESET_PASSWORD") case ResetPassword
  @EnumName("RESET_PASSWORD_ERROR") case ResetPasswordError
  @EnumName("RESTART_AUTHENTICATION") case RestartAuthentication
  @EnumName("RESTART_AUTHENTICATION_ERROR") case RestartAuthenticationError
  @EnumName("INVALID_SIGNATURE") case InvalidSignature
  @EnumName("INVALID_SIGNATURE_ERROR") case InvalidSignatureError
  @EnumName("REGISTER_NODE") case RegisterNode
  @EnumName("REGISTER_NODE_ERROR") case RegisterNodeError
  @EnumName("UNREGISTER_NODE") case UnregisterNode
  @EnumName("UNREGISTER_NODE_ERROR") case UnregisterNodeError
  @EnumName("USER_INFO_REQUEST") case UserInfoRequest
  @EnumName("USER_INFO_REQUEST_ERROR") case UserInfoRequestError
  @EnumName("IDENTITY_PROVIDER_LINK_ACCOUNT") case IdentityProviderLinkAccount
  @EnumName("IDENTITY_PROVIDER_LINK_ACCOUNT_ERROR") case IdentityProviderLinkAccountError
  @EnumName("IDENTITY_PROVIDER_LOGIN") case IdentityProviderLogin
  @EnumName("IDENTITY_PROVIDER_LOGIN_ERROR") case IdentityProviderLoginError
  @EnumName("IDENTITY_PROVIDER_FIRST_LOGIN") case IdentityProviderFirstLogin
  @EnumName("IDENTITY_PROVIDER_FIRST_LOGIN_ERROR") case IdentityProviderFirstLoginError
  @EnumName("IDENTITY_PROVIDER_POST_LOGIN") case IdentityProviderPostLogin
  @EnumName("IDENTITY_PROVIDER_POST_LOGIN_ERROR") case IdentityProviderPostLoginError
  @EnumName("IDENTITY_PROVIDER_RESPONSE") case IdentityProviderResponse
  @EnumName("IDENTITY_PROVIDER_RESPONSE_ERROR") case IdentityProviderResponseError
  @EnumName("IDENTITY_PROVIDER_RETRIEVE_TOKEN") case IdentityProviderRetrieveToken
  @EnumName("IDENTITY_PROVIDER_RETRIEVE_TOKEN_ERROR") case IdentityProviderRetrieveTokenError
  @EnumName("IMPERSONATE") case Impersonate
  @EnumName("IMPERSONATE_ERROR") case ImpersonateError
  @EnumName("CUSTOM_REQUIRED_ACTION") case CustomRequiredAction
  @EnumName("CUSTOM_REQUIRED_ACTION_ERROR") case CustomRequiredActionError
  @EnumName("EXECUTE_ACTIONS") case ExecuteActions
  @EnumName("EXECUTE_ACTIONS_ERROR") case ExecuteActionsError
  @EnumName("EXECUTE_ACTION_TOKEN") case ExecuteActionToken
  @EnumName("EXECUTE_ACTION_TOKEN_ERROR") case ExecuteActionTokenError
  @EnumName("CLIENT_INFO") case ClientInfo
  @EnumName("CLIENT_INFO_ERROR") case ClientInfoError
  @EnumName("CLIENT_REGISTER") case ClientRegister
  @EnumName("CLIENT_REGISTER_ERROR") case ClientRegisterError
  @EnumName("CLIENT_UPDATE") case ClientUpdate
  @EnumName("CLIENT_UPDATE_ERROR") case ClientUpdateError
  @EnumName("CLIENT_DELETE") case ClientDelete
  @EnumName("CLIENT_DELETE_ERROR") case ClientDeleteError
  @EnumName("CLIENT_INITIATED_ACCOUNT_LINKING") case ClientInitiatedAccountLinking
  @EnumName("CLIENT_INITIATED_ACCOUNT_LINKING_ERROR") case ClientInitiatedAccountLinkingError
  @EnumName("TOKEN_EXCHANGE") case TokenExchange
  @EnumName("TOKEN_EXCHANGE_ERROR") case TokenExchangeError
  @EnumName("OAUTH2_DEVICE_AUTH") case OAuth2DeviceAuth
  @EnumName("OAUTH2_DEVICE_AUTH_ERROR") case OAuth2DeviceAuthError
  @EnumName("OAUTH2_DEVICE_VERIFY_USER_CODE") case OAuth2DeviceVerifyUserCode
  @EnumName("OAUTH2_DEVICE_VERIFY_USER_CODE_ERROR") case OAuth2DeviceVerifyUserCodeError
  @EnumName("OAUTH2_DEVICE_CODE_TO_TOKEN") case OAuth2DeviceCodeToToken
  @EnumName("OAUTH2_DEVICE_CODE_TO_TOKEN_ERROR") case OAuth2DeviceCodeToTokenError
  @EnumName("AUTHREQID_TO_TOKEN") case AuthReqIdToToken
  @EnumName("AUTHREQID_TO_TOKEN_ERROR") case AuthReqIdToTokenError
  @EnumName("PERMISSION_TOKEN") case PermissionToken
  @EnumName("PERMISSION_TOKEN_ERROR") case PermissionTokenError
  @EnumName("DELETE_ACCOUNT") case DeleteAccount
  @EnumName("DELETE_ACCOUNT_ERROR") case DeleteAccountError
  @EnumName("PUSHED_AUTHORIZATION_REQUEST") case PushedAuthorizationRequest
  @EnumName("PUSHED_AUTHORIZATION_REQUEST_ERROR") case PushedAuthorizationRequestError
  @EnumName("USER_DISABLED_BY_PERMANENT_LOCKOUT") case UserDisabledByPermanentLockout
  @EnumName("USER_DISABLED_BY_PERMANENT_LOCKOUT_ERROR") case UserDisabledByPermanentLockoutError
  @EnumName("USER_DISABLED_BY_TEMPORARY_LOCKOUT") case UserDisabledByTemporaryLockout
  @EnumName("USER_DISABLED_BY_TEMPORARY_LOCKOUT_ERROR") case UserDisabledByTemporaryLockoutError
  @EnumName("OAUTH2_EXTENSION_GRANT") case OAuth2ExtensionGrant
  @EnumName("OAUTH2_EXTENSION_GRANT_ERROR") case OAuth2ExtensionGrantError
  @EnumName("FEDERATED_IDENTITY_OVERRIDE_LINK") case FederatedIdentityOverrideLink
  @EnumName("FEDERATED_IDENTITY_OVERRIDE_LINK_ERROR") case FederatedIdentityOverrideLinkError
  @EnumName("UPDATE_CREDENTIAL") case UpdateCredential
  @EnumName("UPDATE_CREDENTIAL_ERROR") case UpdateCredentialError
  @EnumName("REMOVE_CREDENTIAL") case RemoveCredential
  @EnumName("REMOVE_CREDENTIAL_ERROR") case RemoveCredentialError
  @EnumName("INVITE_ORG") case InviteOrg
  @EnumName("INVITE_ORG_ERROR") case InviteOrgError
  @EnumName("USER_SESSION_DELETED") case UserSessionDeleted
  @EnumName("USER_SESSION_DELETED_ERROR") case UserSessionDeletedError
  @EnumName("VERIFIABLE_CREDENTIAL_REQUEST") case VerifiableCredentialRequest
  @EnumName("VERIFIABLE_CREDENTIAL_REQUEST_ERROR") case VerifiableCredentialRequestError
  @EnumName("VERIFIABLE_CREDENTIAL_OFFER_REQUEST") case VerifiableCredentialOfferRequest
  @EnumName("VERIFIABLE_CREDENTIAL_OFFER_REQUEST_ERROR") case VerifiableCredentialOfferRequestError
  @EnumName("VERIFIABLE_CREDENTIAL_NONCE_REQUEST") case VerifiableCredentialNonceRequest
  @EnumName("VERIFIABLE_CREDENTIAL_NONCE_REQUEST_ERROR") case VerifiableCredentialNonceRequestError
  @EnumName("VERIFIABLE_CREDENTIAL_CREATE_OFFER") case VerifiableCredentialCreateOffer
  @EnumName("VERIFIABLE_CREDENTIAL_CREATE_OFFER_ERROR") case VerifiableCredentialCreateOfferError
  @EnumName("VERIFIABLE_CREDENTIAL_PRE_AUTHORIZED_GRANT") case VerifiableCredentialPreAuthorizedGrant
  @EnumName("VERIFIABLE_CREDENTIAL_PRE_AUTHORIZED_GRANT_ERROR") case VerifiableCredentialPreAuthorizedGrantError
  @EnumName("JWT_AUTHORIZATION_GRANT") case JwtAuthorizationGrant
  @EnumName("JWT_AUTHORIZATION_GRANT_ERROR") case JwtAuthorizationGrantError

  /** A name that no other case has. */
  @EnumOther case Other(name: String)
}
