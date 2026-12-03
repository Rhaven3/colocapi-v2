package fr.coloc.api.common.security;

import jakarta.servlet.http.Cookie;

/** Cookie d'accès des colocataires, pour les tests. */
public final class ColocAccessCookies {

    private ColocAccessCookies() {}

    /** Cookie que l'API remet en échange du code d'accès {@code code}. */
    public static Cookie forCode(String code) {
        return new Cookie(
                ColocAccess.COOKIE_NAME, new ColocAccess(code).cookie().getValue());
    }
}
