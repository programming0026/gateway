package com.juniverse.admin.gateway.dto;

import com.juniverse.admin.gateway.enums.IpRuleType;
import com.juniverse.admin.gateway.validation.ValidCidr;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Data to create or update an IP range rule.
 *
 * @param routeName the route the rule applies to (null: every route)
 * @param cidr      the CIDR range or single IP
 * @param ruleType  allow or deny
 * @param active    whether the rule is active
 * @author Java Universe
 */
@Schema(description = "Data to create or update an IP range rule")
public record IpRangeRuleRequestDto(
		@Schema(description = "Route the rule applies to. Empty or null means every route", example = "project-a")
		@Size(max = 100) String routeName,
		@Schema(description = "CIDR range (IPv4 or IPv6) or a single IP address", example = "10.0.0.0/8")
		@NotBlank @Size(max = 50) @ValidCidr String cidr,
		@Schema(description = "DENY always wins; ALLOW restricts the route to the listed ranges", example = "ALLOW")
		@NotNull IpRuleType ruleType,
		@Schema(description = "Whether the rule is active. Defaults to true on create and keeps the current value on update",
				example = "true")
		Boolean active) {

}
