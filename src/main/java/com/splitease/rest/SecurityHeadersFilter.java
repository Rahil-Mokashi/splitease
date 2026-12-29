package com.splitease.rest;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * Adds security headers to every response, pages and API alike.
 * The page loads only its own bundled files, so everything else is refused.
 * Inline styles stay allowed because AngularJS (ng-style) and jQuery (fadeIn) set them.
 */
@WebFilter("/*")
public class SecurityHeadersFilter implements Filter {

    static final String CSP = "default-src 'self'; style-src 'self' 'unsafe-inline'; img-src 'self' data:; "
            + "object-src 'none'; base-uri 'self'; form-action 'self'; frame-ancestors 'none'";

    @Override
    public void doFilter(ServletRequest req, ServletResponse res, FilterChain chain)
            throws IOException, ServletException {
        HttpServletResponse http = (HttpServletResponse) res;
        http.setHeader("Content-Security-Policy", CSP);
        http.setHeader("X-Content-Type-Options", "nosniff");
        http.setHeader("Referrer-Policy", "no-referrer");
        if (((HttpServletRequest) req).getServletPath().startsWith("/api")) {
            http.setHeader("Cache-Control", "no-store");      // balances must never come from a cache
        }
        chain.doFilter(req, res);
    }
}
