package com.juniverse.gateway.model;

import java.time.LocalDateTime;

import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;

import com.juniverse.gateway.enums.IpRuleType;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Allow or deny rule for a CIDR range, global or for one route. The table is
 * maintained by the admin-gateway project; this project only reads it.
 *
 * @author Java Universe
 */
@Table("ip_range_rule")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IpRangeRule {

	/** The id. */
	@Id
	@Column("ip_range_rule_id")
	private Long id;

	/** The route name the rule applies to (null or blank means every route). */
	@Column("route_name")
	private String routeName;

	/** The CIDR range (e.g. 10.0.0.0/8) or a single IP address. */
	@Column("cidr")
	private String cidr;

	/** The rule type. */
	@Column("rule_type")
	private IpRuleType ruleType;

	/** Whether the rule is currently active. */
	@Column("active")
	private Boolean active;

	/** The creation date and time. */
	@Column("creation_datetime")
	@CreatedDate
	private LocalDateTime creationDatetime;

	/** The last modification date and time. */
	@Column("modification_datetime")
	@LastModifiedDate
	private LocalDateTime modificationDatetime;

}
