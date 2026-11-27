package com.juniverse.gateway.service;

import java.util.ArrayList;
import java.util.List;

import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.scripting.support.ResourceScriptSource;
import org.springframework.stereotype.Service;

import com.juniverse.gateway.dto.RateLimitConfigDto;
import com.juniverse.gateway.dto.RateLimitResultDto;
import com.juniverse.gateway.util.Constants;

import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Mono;

/**
 * Token bucket rate limiter backed by Redis, so the counters are shared by all
 * the gateway instances. It reuses the Lua script shipped with Spring Cloud
 * Gateway but resolves the configuration per call, which allows limits that
 * change at runtime. If Redis fails the request is allowed (fail open).
 *
 * @author Java Universe
 */
@Service
@Slf4j
public class RedisRateLimiterServiceImpl implements RateLimiterService {

	/** The Redis template. */
	private final ReactiveStringRedisTemplate redisTemplate;

	/** The rate limit config service. */
	private final RateLimitConfigService rateLimitConfigService;

	/** The token bucket Lua script. */
	private final RedisScript<List<Long>> script;

	/**
	 * Instantiates a new Redis rate limiter service.
	 *
	 * @param redisTemplate          the Redis template
	 * @param rateLimitConfigService the rate limit config service
	 */
	@SuppressWarnings({ "unchecked", "rawtypes" })
	public RedisRateLimiterServiceImpl(ReactiveStringRedisTemplate redisTemplate,
			RateLimitConfigService rateLimitConfigService) {
		this.redisTemplate = redisTemplate;
		this.rateLimitConfigService = rateLimitConfigService;
		DefaultRedisScript<List<Long>> redisScript = new DefaultRedisScript<>();
		redisScript.setScriptSource(new ResourceScriptSource(new ClassPathResource(Constants.RATE_LIMIT_SCRIPT_PATH)));
		redisScript.setResultType((Class) List.class);
		this.script = redisScript;
	}

	/**
	 * Consumes one token of the bucket that belongs to the route and client.
	 *
	 * @param routeName the route name
	 * @param clientIp  the client IP address
	 * @return the result
	 */
	@Override
	public Mono<RateLimitResultDto> consume(String routeName, String clientIp) {
		return rateLimitConfigService.findByRoute(routeName)
				.flatMap(config -> execute(routeName, clientIp, config));
	}

	/**
	 * Consumes one token of the bucket that belongs to the route and identity.
	 *
	 * @param routeName the route name
	 * @param identity  the identity of the caller
	 * @return the result, or empty when the route has no identity limit
	 */
	@Override
	public Mono<RateLimitResultDto> consumeIdentity(String routeName, String identity) {
		return rateLimitConfigService.findIdentityByRoute(routeName)
				.flatMap(config -> execute(routeName, Constants.IDENTITY_BUCKET_PREFIX + identity, config));
	}

	/**
	 * Consumes one token of the bucket of a scope and a client, with the limit given.
	 *
	 * @param scope    where the bucket lives
	 * @param clientIp the client IP address
	 * @param config   the limit
	 * @return the result
	 */
	@Override
	public Mono<RateLimitResultDto> consume(String scope, String clientIp, RateLimitConfigDto config) {
		return execute(scope, clientIp, config);
	}

	/**
	 * Consumes one token of the bucket of a scope and an identity, with the limit given.
	 *
	 * @param scope    where the bucket lives
	 * @param identity the identity of the caller
	 * @param config   the limit
	 * @return the result
	 */
	@Override
	public Mono<RateLimitResultDto> consumeIdentity(String scope, String identity, RateLimitConfigDto config) {
		return execute(scope, Constants.IDENTITY_BUCKET_PREFIX + identity, config);
	}

	/**
	 * Runs the token bucket script in Redis.
	 *
	 * @param routeName the route name
	 * @param clientIp  the client IP address
	 * @param config    the configuration to apply
	 * @return the result
	 */
	private Mono<RateLimitResultDto> execute(String routeName, String clientIp, RateLimitConfigDto config) {
		String bucket = Constants.RATE_LIMIT_KEY_PREFIX + ".{" + routeName + ":" + clientIp + "}";
		List<String> keys = List.of(bucket + ".tokens", bucket + ".timestamp");
		// The empty third argument makes the script use the Redis server time.
		List<String> args = List.of(String.valueOf(config.replenishRate()), String.valueOf(config.burstCapacity()), "",
				String.valueOf(Constants.RATE_LIMIT_REQUESTED_TOKENS));

		return redisTemplate.execute(script, keys, args)
				.reduce(new ArrayList<Long>(), (accumulator, values) -> {
					accumulator.addAll(values);
					return accumulator;
				})
				.map(values -> new RateLimitResultDto(values.get(0) == 1L, values.size() > 1 ? values.get(1) : -1L,
						config))
				.onErrorResume(error -> {
					log.error("Rate limiter unavailable; allowing request for route {} and IP {}", routeName,
							clientIp, error);
					return Mono.just(new RateLimitResultDto(true, -1L, config));
				});
	}

}
