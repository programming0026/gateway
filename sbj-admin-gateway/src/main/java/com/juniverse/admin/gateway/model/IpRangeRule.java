package com.juniverse.admin.gateway.model;

import com.juniverse.admin.gateway.enums.IpRuleType;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Allow or deny rule for a CIDR range, global or for one route.
 *
 * @author Java Universe
 */
@Entity
@Table(name = "ip_range_rule")
@Getter
@Setter
@NoArgsConstructor
public class IpRangeRule extends AuditableEntity {

	/** The id. */
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "ip_range_rule_id")
	private Long id;

	/** The route name (null: every route). */
	@Column(name = "route_name")
	private String routeName;

	/** The CIDR range or single IP. */
	@Column(name = "cidr", nullable = false)
	private String cidr;

	/** The rule type. */
	@Enumerated(EnumType.STRING)
	@Column(name = "rule_type", nullable = false)
	private IpRuleType ruleType;

	/** Whether the rule is active. */
	@Column(name = "active", nullable = false)
	private boolean active = true;

}
