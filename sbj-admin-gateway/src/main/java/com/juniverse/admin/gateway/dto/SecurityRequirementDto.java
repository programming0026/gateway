package com.juniverse.admin.gateway.dto;

import java.util.Set;

import com.juniverse.admin.gateway.enums.SecurityKind;

/**
 * The security an operation asks for.
 *
 * @param kinds the kinds of the schemes it references; empty when the operation is public
 * @author Java Universe
 */
public record SecurityRequirementDto(Set<SecurityKind> kinds) {
}
