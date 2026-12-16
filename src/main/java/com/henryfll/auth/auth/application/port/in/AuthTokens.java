package com.henryfll.auth.auth.application.port.in;

import java.time.Instant;
import java.util.UUID;

/**
 * Tokens emitidos por un login o un refresh.
 *
 * @param refreshToken valor en claro del refresh token. Solo se conoce en este momento: en base de
 *     datos se guarda su hash.
 * @param usesRefreshCookie {@code true} si el refresh token viaja en cookie HttpOnly; si no, en el
 *     body.
 */
public record AuthTokens(
    String accessToken,
    Instant accessTokenExpiresAt,
    long expiresInSeconds,
    String refreshToken,
    Instant refreshTokenExpiresAt,
    String applicationCode,
    boolean usesRefreshCookie,
    UUID sessionId) {

  @Override
  public String toString() {
    return "AuthTokens[application="
        + applicationCode
        + ", session="
        + sessionId
        + ", accessToken=***, refreshToken=***]";
  }
}
