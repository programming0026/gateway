package com.juniverse.gateway.dto;

/**
 * Quota of each authenticated caller on a route.
 *
 * @param daily   requests allowed per UTC day, or {@code null} for no daily quota
 * @param monthly requests allowed per UTC month, or {@code null} for no monthly quota
 * @author Java Universe
 */
public record QuotaConfigDto(Long daily, Long monthly) {

	/**
	 * Tells whether the quota limits anything.
	 *
	 * @return true when at least one of the two is set
	 */
	public boolean isActive() {
		return daily != null || monthly != null;
	}
}
