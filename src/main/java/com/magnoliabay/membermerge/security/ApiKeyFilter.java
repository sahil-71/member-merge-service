package com.magnoliabay.membermerge.security;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HashMap;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/** One API key per ACO. The key, never the request, decides the tenant. No keys configured means no access. */
@Component
public class ApiKeyFilter extends OncePerRequestFilter {

	public static final String TENANT = "tenant";

	private final Map<String, String> keyByTenant = new HashMap<>();

	ApiKeyFilter(@Value("${app.api-keys:}") String apiKeys) {
		for (String entry : apiKeys.split(",")) {
			String[] parts = entry.trim().split(":", 2);
			if (parts.length == 2 && !parts[0].isBlank() && !parts[1].isBlank()) {
				keyByTenant.put(parts[0], parts[1]);
			}
		}
	}

	@Override
	protected boolean shouldNotFilter(HttpServletRequest request) {
		return !request.getServletPath().startsWith("/api/") && !request.getRequestURI().startsWith("/api/");
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		String given = request.getHeader("X-API-Key");
		if (given != null) {
			for (var entry : keyByTenant.entrySet()) {
				if (MessageDigest.isEqual(entry.getValue().getBytes(StandardCharsets.UTF_8),
						given.getBytes(StandardCharsets.UTF_8))) {
					request.setAttribute(TENANT, entry.getKey());
					chain.doFilter(request, response);
					return;
				}
			}
		}
		response.sendError(HttpServletResponse.SC_UNAUTHORIZED);
	}
}
