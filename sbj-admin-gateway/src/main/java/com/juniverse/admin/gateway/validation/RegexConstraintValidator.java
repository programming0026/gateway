package com.juniverse.admin.gateway.validation;

import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

/**
 * Validator of {@link ValidRegex}.
 *
 * @author Java Universe
 */
public class RegexConstraintValidator implements ConstraintValidator<ValidRegex, String> {

	/**
	 * Checks the value.
	 *
	 * @param value   the value
	 * @param context the context
	 * @return {@code true} if the value is null or compiles as a regular expression
	 */
	@Override
	public boolean isValid(String value, ConstraintValidatorContext context) {
		if (value == null) {
			return true;
		}
		try {
			Pattern.compile(value);
			return true;
		} catch (PatternSyntaxException e) {
			return false;
		}
	}

}
