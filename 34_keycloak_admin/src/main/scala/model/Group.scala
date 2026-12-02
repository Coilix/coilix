package dev.coilix.keycloak.admin
package model

import dev.coilix.json.DecoderObject

/**
 * A group (`GroupRepresentation`).
 *
 * @param path
 *   the path of the group, such as `/staff/parts`
 * @param subGroupCount
 *   how many direct subgroups the group has
 * @param subGroups
 *   the subgroups, when the call returns them
 */
case class Group(
  id:            GroupId,
  name:          String,
  description:   Option[String]            = None,
  path:          Option[String]            = None,
  parentId:      Option[GroupId]           = None,
  subGroupCount: Option[Long]              = None,
  subGroups:     List[Group]               = Nil,
  attributes:    Map[String, List[String]] = Map.empty,
  realmRoles:    List[String]              = Nil,
  clientRoles:   Map[String, List[String]] = Map.empty,
  access:        Map[String, Boolean]      = Map.empty
) derives DecoderObject
