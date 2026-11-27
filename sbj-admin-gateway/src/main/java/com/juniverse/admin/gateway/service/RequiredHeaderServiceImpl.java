package com.juniverse.admin.gateway.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.juniverse.admin.gateway.dto.PageDto;
import com.juniverse.admin.gateway.dto.RequiredHeaderDto;
import com.juniverse.admin.gateway.dto.RequiredHeaderRequestDto;
import com.juniverse.admin.gateway.exception.ServicioException;
import com.juniverse.admin.gateway.model.RequiredHeader;
import com.juniverse.admin.gateway.repository.RequiredHeaderRepository;
import com.juniverse.admin.gateway.util.Constants;
import com.juniverse.admin.gateway.util.PageUtils;
import com.juniverse.admin.gateway.util.TextUtils;
import com.juniverse.admin.gateway.util.TimeUtils;

import lombok.RequiredArgsConstructor;

/**
 * Default {@link RequiredHeaderService}. The gateway applies the changes when
 * its header rules cache expires.
 *
 * @author Java Universe
 */
@Service
@RequiredArgsConstructor
public class RequiredHeaderServiceImpl implements RequiredHeaderService {

	/** The required header repository. */
	private final RequiredHeaderRepository requiredHeaderRepository;

	/** The route reference service. */
	private final RouteReferenceService routeReferenceService;

	/**
	 * Finds a page of required headers.
	 *
	 * @param routeName the route to filter by
	 * @param page      the zero based page number
	 * @param size      the page size
	 * @return the page
	 */
	@Override
	@Transactional(readOnly = true)
	public PageDto<RequiredHeaderDto> findAll(String routeName, int page, int size) {
		Pageable pageable = PageUtils.pageable(page, size);
		Page<RequiredHeader> result = StringUtils.hasText(routeName)
				? requiredHeaderRepository.findByRouteName(routeName.trim(), pageable)
				: requiredHeaderRepository.findAll(pageable);
		return PageUtils.toDto(result, this::toDto);
	}

	/**
	 * Finds a required header.
	 *
	 * @param id the id
	 * @return the required header
	 */
	@Override
	@Transactional(readOnly = true)
	public RequiredHeaderDto findById(Long id) {
		return toDto(find(id));
	}

	/**
	 * Creates a required header.
	 *
	 * @param request the data of the required header
	 * @return the created required header
	 */
	@Override
	@Transactional
	public RequiredHeaderDto create(RequiredHeaderRequestDto request) {
		RequiredHeader header = new RequiredHeader();
		apply(header, request);
		return toDto(requiredHeaderRepository.save(header));
	}

	/**
	 * Updates a required header.
	 *
	 * @param id      the id
	 * @param request the new data
	 * @return the updated required header
	 */
	@Override
	@Transactional
	public RequiredHeaderDto update(Long id, RequiredHeaderRequestDto request) {
		RequiredHeader header = find(id);
		apply(header, request);
		return toDto(requiredHeaderRepository.save(header));
	}

	/**
	 * Deletes a required header.
	 *
	 * @param id the id
	 */
	@Override
	@Transactional
	public void delete(Long id) {
		requiredHeaderRepository.delete(find(id));
	}

	/**
	 * Finds a required header or fails with a 404.
	 *
	 * @param id the id
	 * @return the required header
	 */
	private RequiredHeader find(Long id) {
		return requiredHeaderRepository.findById(id)
				.orElseThrow(() -> ServicioException.notFound(Constants.REQUIRED_HEADER_LABEL, id));
	}

	/**
	 * Copies the request into the entity. A blank route name means every route.
	 *
	 * @param header  the entity
	 * @param request the request
	 */
	private void apply(RequiredHeader header, RequiredHeaderRequestDto request) {
		String routeName = TextUtils.blankToNull(request.routeName());
		if (routeName != null) {
			routeReferenceService.requireExistingRoute(routeName);
		}
		header.setRouteName(routeName);
		header.setHeaderName(request.headerName().trim());
		header.setValuePattern(TextUtils.blankToNull(request.valuePattern()));
		if (request.active() != null) {
			header.setActive(request.active());
		}
	}

	/**
	 * Converts the entity into a DTO.
	 *
	 * @param header the entity
	 * @return the DTO
	 */
	private RequiredHeaderDto toDto(RequiredHeader header) {
		return new RequiredHeaderDto(header.getId(), header.getRouteName(), header.getHeaderName(),
				header.getValuePattern(), header.isActive(), TimeUtils.toInstant(header.getCreationDatetime()),
				TimeUtils.toInstant(header.getModificationDatetime()));
	}

}
