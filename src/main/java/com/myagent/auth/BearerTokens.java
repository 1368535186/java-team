package com.myagent.auth;

import jakarta.servlet.http.HttpServletRequest;

final class BearerTokens {

    private BearerTokens() {
    }

    static String from(HttpServletRequest request) {
        String header = request.getHeader("Authorization");
        if (header == null || !header.startsWith("Bearer ")) {
            return null;
        }
        String token = header.substring("Bearer ".length()).trim();
        return token.isEmpty() ? null : token;
    }
}
