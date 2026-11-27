package com.juniverse.admin.gateway.dto;

/**
 * The service an import calls.
 *
 * @param uri      its origin ({@code scheme://host[:port]}); the gateway ignores any path of a route URI
 * @param basePath the base path of its server (e.g. {@code /v1}), empty when it has none
 * @author Java Universe
 */
public record OpenApiTargetDto(String uri, String basePath) {
}
