package com.henryfll.auth.apps.domain;

/** Cómo recibe y envía un cliente su refresh token. */
public enum RefreshDelivery {
  /**
   * Cookie {@code HttpOnly; SameSite=Strict}. Solo funciona si el frontend y la API comparten
   * sitio.
   */
  COOKIE,
  /** En el body de la respuesta y en el de {@code /refresh}. Funciona desde cualquier dominio. */
  BODY;

  /** Valor por defecto de cada plataforma: cookie solo para web (mismo sitio). */
  public static RefreshDelivery defaultFor(ClientPlatform platform) {
    return platform == ClientPlatform.WEB ? COOKIE : BODY;
  }
}
