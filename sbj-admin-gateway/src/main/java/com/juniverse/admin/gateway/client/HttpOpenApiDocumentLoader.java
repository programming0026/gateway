package com.juniverse.admin.gateway.client;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.juniverse.admin.gateway.exception.ServicioException;
import com.juniverse.admin.gateway.util.Constants;
import com.juniverse.admin.gateway.util.OpenApiUrlValidator;

import lombok.extern.slf4j.Slf4j;

/**
 * Downloads OpenAPI documents with the JDK HTTP client. It never follows redirects (a redirect could
 * point to an address the validator would not allow), limits the time and the size, and checks the
 * address with {@link OpenApiUrlValidator} before connecting.
 *
 * @author Java Universe
 */
@Component
@Slf4j
public class HttpOpenApiDocumentLoader implements OpenApiDocumentLoader {

	/** Seconds to connect. */
	private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(10);

	/** Seconds to get the whole answer. */
	private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(20);

	/** Whether loopback and private addresses are allowed. */
	private final boolean allowPrivateHosts;

	/** The HTTP client. */
	private final HttpClient httpClient = HttpClient.newBuilder().connectTimeout(CONNECT_TIMEOUT)
			.followRedirects(HttpClient.Redirect.NEVER).build();

	/**
	 * Instantiates the loader.
	 *
	 * @param allowPrivateHosts whether loopback and private addresses are allowed
	 */
	public HttpOpenApiDocumentLoader(@Value("${admin.openapi.allow-private-hosts:false}") boolean allowPrivateHosts) {
		this.allowPrivateHosts = allowPrivateHosts;
	}

	/**
	 * Downloads the document.
	 *
	 * @param url the http or https address
	 * @return the text of the document
	 */
	@Override
	public String load(String url) {
		URI uri = OpenApiUrlValidator.validate(url, allowPrivateHosts, OpenApiUrlValidator::resolve);
		HttpRequest request = HttpRequest.newBuilder(uri).timeout(REQUEST_TIMEOUT)
				.header("Accept", "application/json, application/yaml, text/yaml, */*").GET().build();
		try {
			HttpResponse<InputStream> response = httpClient.send(request, HttpResponse.BodyHandlers.ofInputStream());
			try (InputStream body = response.body()) {
				if (response.statusCode() != 200) {
					throw ServicioException.badRequest(String.format(Constants.OPENAPI_DOWNLOAD_FAILED_FORMAT,
							"status " + response.statusCode()));
				}
				byte[] bytes = body.readNBytes(Constants.OPENAPI_MAX_BYTES + 1);
				if (bytes.length > Constants.OPENAPI_MAX_BYTES) {
					throw ServicioException.badRequest(Constants.OPENAPI_TOO_BIG_MESSAGE);
				}
				return new String(bytes, StandardCharsets.UTF_8);
			}
		} catch (IOException e) {
			log.warn("Could not download the OpenAPI document from {}", uri.getHost(), e);
			throw ServicioException.badRequest(String.format(Constants.OPENAPI_DOWNLOAD_FAILED_FORMAT,
					e.getClass().getSimpleName()));
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw ServicioException.badRequest(String.format(Constants.OPENAPI_DOWNLOAD_FAILED_FORMAT, "interrupted"));
		}
	}
}
