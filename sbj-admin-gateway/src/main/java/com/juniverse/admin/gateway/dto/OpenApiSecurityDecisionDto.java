package com.juniverse.admin.gateway.dto;

import java.util.List;

import com.juniverse.admin.gateway.enums.AuthMode;

/**
 * The security an import decided for a route.
 *
 * @param authMode the authentication to configure, or null for none
 * @param enabled  whether the route is enabled (false when it needs security the import cannot create)
 * @param notes    things to know about it
 * @author Java Universe
 */
public record OpenApiSecurityDecisionDto(AuthMode authMode, boolean enabled, List<String> notes) {
}
