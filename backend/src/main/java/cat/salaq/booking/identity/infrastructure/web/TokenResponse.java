package cat.salaq.booking.identity.infrastructure.web;

/** OAuth 2.0 style token response. */
record TokenResponse(String accessToken, String tokenType, long expiresInSeconds) {

    static TokenResponse bearer(String accessToken, long expiresInSeconds) {
        return new TokenResponse(accessToken, "Bearer", expiresInSeconds);
    }
}
