package com.juniverse.admin.gateway.dto;

import java.time.Instant;

import com.juniverse.admin.gateway.enums.IpRuleType;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * An IP range rule.
 *
 * @param id                   the id
 * @param routeName            the route the rule applies to (null: every route)
 * @param cidr                 the CIDR range or single IP
 * @param ruleType             allow or deny
 * @param active               whether the rule is active
 * @param creationDatetime     when it was created (UTC)
 * @param modificationDatetime when it was last modified (UTC)
 * @author Java Universe
 */
@Schema(description = "An IP range rule")
public record IpRangeRuleDto(
		@Schema(description = "Rule id", example = "1") Long id,
		@Schema(description = "Route the rule applies to; null means every route", example = "project-a") String routeName,
		@Schema(description = "CIDR range or single IP address", example = "10.0.0.0/8") String cidr,
		@Schema(description = "Rule type", example = "ALLOW") IpRuleType ruleType,
		@Schema(description = "Whether the rule is active", example = "true") boolean active,
		@Schema(description = "Creation date and time (UTC)") Instant creationDatetime,
		@Schema(description = "Last modification date and time (UTC)") Instant modificationDatetime) {

}
