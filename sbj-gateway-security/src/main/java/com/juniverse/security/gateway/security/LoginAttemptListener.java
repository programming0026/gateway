package com.juniverse.security.gateway.security;

import org.springframework.context.event.EventListener;
import org.springframework.security.authentication.event.AuthenticationFailureBadCredentialsEvent;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;

/**
 * Feeds the {@link LoginAttemptService} with the result of every authentication: a wrong user or password
 * is a failed attempt, a valid one clears the count of that user.
 *
 * @author Java Universe
 */
@Component
@RequiredArgsConstructor
public class LoginAttemptListener {

	/** The failed attempts. */
	private final LoginAttemptService loginAttemptService;

	/**
	 * A wrong password or an unknown user.
	 *
	 * @param event the event
	 */
	@EventListener
	public void onFailure(AuthenticationFailureBadCredentialsEvent event) {
		loginAttemptService.recordFailure(event.getAuthentication().getName());
	}

	/**
	 * A valid authentication.
	 *
	 * @param event the event
	 */
	@EventListener
	public void onSuccess(AuthenticationSuccessEvent event) {
		loginAttemptService.reset(event.getAuthentication().getName());
	}

}
