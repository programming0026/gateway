package com.juniverse.gateway.dto;

import java.util.regex.Pattern;

/**
 * A header requirement.
 *
 * @param headerName   the header name
 * @param valuePattern the pattern the whole value must match (null: any non blank value)
 * @author Java Universe
 */
public record RequiredHeaderDto(String headerName, Pattern valuePattern) {

}
