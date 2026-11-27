package com.juniverse.security.gateway.util;

import java.util.function.Function;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import com.juniverse.security.gateway.dto.PageDto;

/**
 * Pagination helpers.
 *
 * @author Java Universe
 */
public final class PageUtils {

	/**
	 * Instantiates a new page utils. Not intended to be instantiated.
	 */
	private PageUtils() {
		throw new UnsupportedOperationException("Utility class");
	}

	/**
	 * Builds a request for a page ordered by id. The size is limited to
	 * {@link Constants#MAX_PAGE_SIZE}.
	 *
	 * @param page the zero based page number
	 * @param size the page size
	 * @return the page request
	 */
	public static Pageable pageable(int page, int size) {
		return PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), Constants.MAX_PAGE_SIZE),
				Sort.by("id"));
	}

	/**
	 * Converts a page of entities into a page of DTOs.
	 *
	 * @param page   the page of entities
	 * @param mapper the entity to DTO mapper
	 * @param <E>    the entity type
	 * @param <D>    the DTO type
	 * @return the page of DTOs
	 */
	public static <E, D> PageDto<D> toDto(Page<E> page, Function<E, D> mapper) {
		return new PageDto<>(page.getContent().stream().map(mapper).toList(), page.getNumber(), page.getSize(),
				page.getTotalElements(), page.getTotalPages());
	}

}
