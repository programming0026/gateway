package com.juniverse.admin.gateway.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import com.juniverse.admin.gateway.service.LegacyRouteMigrationService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Converts the routes that have only a path into routes with endpoints when the application starts
 * (once: later starts find nothing to convert). A failure, for example because the database does not
 * have the endpoints table yet, is logged and does not stop the application.
 *
 * @author Java Universe
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class LegacyRouteMigrationRunner implements ApplicationRunner {

	/** The migration. */
	private final LegacyRouteMigrationService migrationService;

	/** Whether the migration runs at start-up. */
	@Value("${admin.routes.migrate-legacy:true}")
	private boolean enabled;

	/**
	 * Runs the migration.
	 *
	 * @param args the arguments
	 */
	@Override
	public void run(ApplicationArguments args) {
		if (!enabled) {
			return;
		}
		try {
			int converted = migrationService.migrate();
			if (converted > 0) {
				log.info("Converted {} routes to endpoints", converted);
			}
		} catch (RuntimeException e) {
			log.warn("The routes could not be converted to endpoints; they keep working as they are", e);
		}
	}
}
