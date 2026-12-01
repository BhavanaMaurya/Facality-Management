package com.checkats.security;

import com.checkats.entity.User;
import com.checkats.entity.enums.Permission;
import com.checkats.repository.UserRepository;
import com.checkats.service.PermissionService;
import lombok.RequiredArgsConstructor;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Set;

/**
 * Turns a valid JWT into an {@link AuthUser}. The user, their role and the role's permissions are loaded from the
 * database so that deactivation, password changes and role changes take effect immediately, without waiting for the
 * token to expire.
 */
@Component
@RequiredArgsConstructor
public class UserJwtAuthenticationConverter implements Converter<Jwt, AbstractAuthenticationToken> {

    private final UserRepository userRepository;
    private final PermissionService permissionService;

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        Long userId = parseUserId(jwt.getSubject());
        User user = userRepository.findDetailedById(userId)
                .orElseThrow(() -> new InvalidBearerTokenException("User no longer exists"));
        if (!user.isActive()) {
            throw new DisabledException("Your account is deactivated");
        }
        Object passwordVersion = jwt.getClaims().get(JwtService.PASSWORD_VERSION_CLAIM);
        if (!(passwordVersion instanceof Number version) || version.longValue() != JwtService.passwordVersion(user)) {
            throw new InvalidBearerTokenException("Session expired after a password change");
        }

        Set<Permission> permissions = permissionService.permissionsOf(user.getRole());
        AuthUser principal = new AuthUser(
                user.getId(),
                user.getMobile(),
                user.getFullName(),
                user.getRole().getId(),
                user.getRole().getLevel(),
                user.getDepartment() != null ? user.getDepartment().getId() : null,
                user.isMustChangePassword(),
                permissions);

        List<GrantedAuthority> authorities = permissions.stream()
                .<GrantedAuthority>map(permission -> new SimpleGrantedAuthority(permission.name()))
                .toList();
        return UsernamePasswordAuthenticationToken.authenticated(principal, jwt, authorities);
    }

    private static Long parseUserId(String subject) {
        try {
            return Long.valueOf(subject);
        } catch (NumberFormatException ex) {
            throw new InvalidBearerTokenException("Invalid token subject");
        }
    }
}
