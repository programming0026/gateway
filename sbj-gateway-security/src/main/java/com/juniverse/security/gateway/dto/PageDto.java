package com.juniverse.security.gateway.dto;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * A page of results.
 *
 * @param content       the items of the page
 * @param page          the zero based page number
 * @param size          the page size
 * @param totalElements the total number of items
 * @param totalPages    the total number of pages
 * @param <T>           the item type
 * @author Java Universe
 */
@Schema(description = "A page of results")
public record PageDto<T>(
		@Schema(description = "Items of the page") List<T> content,
		@Schema(description = "Zero based page number", example = "0") int page,
		@Schema(description = "Page size", example = "20") int size,
		@Schema(description = "Total number of items", example = "1") long totalElements,
		@Schema(description = "Total number of pages", example = "1") int totalPages) {

}
