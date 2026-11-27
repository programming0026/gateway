package com.juniverse.admin.gateway.dto;

import java.util.List;

import com.juniverse.admin.gateway.enums.RouteMethod;

/**
 * An operation (method and path) of an OpenAPI document.
 *
 * @param method          the HTTP method
 * @param path            the path template, e.g. {@code /pets/{id}}
 * @param operationId     the operation id, or null
 * @param requiredHeaders the headers the operation requires (without the ones the gateway handles itself)
 * @param security        the security it asks for
 * @author Java Universe
 */
public record ParsedOperationDto(RouteMethod method, String path, String operationId, List<String> requiredHeaders,
		SecurityRequirementDto security) {
}
