package com.juniverse.admin.gateway.validation;

import com.juniverse.admin.gateway.util.CidrUtils;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

/**
 * Validator of {@link ValidCidr}.
 *
 * @author Java Universe
 */
public class CidrConstraintValidator implements ConstraintValidator<ValidCidr, String> {

	/**
	 * Checks the value.
	 *
	 * @param value   the value
	 * @param context the context
	 * @return {@code true} if the value is null or a valid CIDR
	 */
	@Override
	public boolean isValid(String value, ConstraintValidatorContext context) {
		return value == null || CidrUtils.isValidCidr(value);
	}

}
