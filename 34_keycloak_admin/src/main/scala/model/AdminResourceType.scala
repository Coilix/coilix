package dev.coilix.keycloak.admin
package model

import dev.coilix.annotation.EnumName
import dev.coilix.annotation.EnumOther
import dev.coilix.annotation.Enumerated
import dev.coilix.json.JsonObject

/**
 * The kind of object an admin event is about (`ResourceType`).
 *
 * The enum is open: a name Keycloak sends that no case has, from a newer version or an extension, is read into `Other` and
 * written back unchanged.
 */
@Enumerated
enum AdminResourceType derives JsonObject {
  @EnumName("REALM") case Realm
  @EnumName("REALM_ROLE") case RealmRole
  @EnumName("REALM_ROLE_MAPPING") case RealmRoleMapping
  @EnumName("REALM_SCOPE_MAPPING") case RealmScopeMapping
  @EnumName("AUTH_FLOW") case AuthFlow
  @EnumName("AUTH_EXECUTION_FLOW") case AuthExecutionFlow
  @EnumName("AUTH_EXECUTION") case AuthExecution
  @EnumName("AUTHENTICATOR_CONFIG") case AuthenticatorConfig
  @EnumName("REQUIRED_ACTION_CONFIG") case RequiredActionConfig
  @EnumName("REQUIRED_ACTION") case RequiredAction
  @EnumName("IDENTITY_PROVIDER") case IdentityProvider
  @EnumName("IDENTITY_PROVIDER_MAPPER") case IdentityProviderMapper
  @EnumName("PROTOCOL_MAPPER") case ProtocolMapper
  @EnumName("USER") case User
  @EnumName("USER_LOGIN_FAILURE") case UserLoginFailure
  @EnumName("USER_SESSION") case UserSession
  @EnumName("USER_FEDERATION_PROVIDER") case UserFederationProvider
  @EnumName("USER_FEDERATION_MAPPER") case UserFederationMapper
  @EnumName("GROUP") case Group
  @EnumName("GROUP_MEMBERSHIP") case GroupMembership
  @EnumName("CLIENT") case Client
  @EnumName("CLIENT_INITIAL_ACCESS_MODEL") case ClientInitialAccessModel
  @EnumName("CLIENT_ROLE") case ClientRole
  @EnumName("CLIENT_ROLE_MAPPING") case ClientRoleMapping
  @EnumName("CLIENT_SCOPE") case ClientScope
  @EnumName("CLIENT_SCOPE_MAPPING") case ClientScopeMapping
  @EnumName("CLIENT_SCOPE_CLIENT_MAPPING") case ClientScopeClientMapping
  @EnumName("CLUSTER_NODE") case ClusterNode
  @EnumName("COMPONENT") case Component
  @EnumName("AUTHORIZATION_RESOURCE_SERVER") case AuthorizationResourceServer
  @EnumName("AUTHORIZATION_RESOURCE") case AuthorizationResource
  @EnumName("AUTHORIZATION_SCOPE") case AuthorizationScope
  @EnumName("AUTHORIZATION_POLICY") case AuthorizationPolicy
  @EnumName("CUSTOM") case Custom
  @EnumName("USER_PROFILE") case UserProfile
  @EnumName("ORGANIZATION") case Organization
  @EnumName("ORGANIZATION_MEMBERSHIP") case OrganizationMembership
  @EnumName("ORGANIZATION_GROUP") case OrganizationGroup
  @EnumName("ORGANIZATION_GROUP_MEMBERSHIP") case OrganizationGroupMembership
  @EnumName("WORKFLOW") case Workflow

  /** A name that no other case has. */
  @EnumOther case Other(name: String)
}
