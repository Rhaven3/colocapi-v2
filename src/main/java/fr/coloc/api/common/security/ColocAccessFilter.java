package fr.coloc.api.common.security;

import java.io.IOException;
import java.util.List;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/** Authentifie comme colocataire (rôle {@code COLOC}) une requête qui présente un cookie d'accès valide. */
public class ColocAccessFilter extends OncePerRequestFilter {

    private final ColocAccess access;

    public ColocAccessFilter(ColocAccess access) {
        this.access = access;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Cookie[] cookies = request.getCookies();
        if (cookies != null) {
            for (Cookie cookie : cookies) {
                if (ColocAccess.COOKIE_NAME.equals(cookie.getName()) && access.isValidCookie(cookie.getValue())) {
                    SecurityContextHolder.getContext()
                            .setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                                    "coloc", null, List.of(new SimpleGrantedAuthority("ROLE_COLOC"))));
                    break;
                }
            }
        }
        chain.doFilter(request, response);
    }
}
