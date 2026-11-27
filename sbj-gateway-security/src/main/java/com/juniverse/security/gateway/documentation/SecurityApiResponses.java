package com.juniverse.security.gateway.documentation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import com.juniverse.security.gateway.dto.ErrorResponseDto;

import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;

/**
 * Documents the error responses every endpoint of the security API can return.
 *
 * @author Java Universe
 */
@Documented
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@ApiResponses({
		@ApiResponse(responseCode = "400", description = "The request is not valid",
				content = @Content(schema = @Schema(implementation = ErrorResponseDto.class))),
		@ApiResponse(responseCode = "401", description = "Missing or invalid credentials",
				content = @Content),
		@ApiResponse(responseCode = "500", description = "Unexpected error",
				content = @Content(schema = @Schema(implementation = ErrorResponseDto.class))) })
public @interface SecurityApiResponses {

}
