package hu.gov.nav.xsdparsertool.web.security.config;

import java.time.LocalDateTime;
import java.util.Hashtable;
import java.util.List;
import javax.naming.Context;
import javax.naming.NamingException;
import javax.naming.directory.DirContext;
import javax.naming.directory.InitialDirContext;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Component;

import hu.gov.nav.xsdparsertool.web.security.entity.AppUserEntity;
import hu.gov.nav.xsdparsertool.web.security.repository.AppUserRepository;

/**
 * Kizárólag jelszó-hitelesítés az AD-n: jogosultságok az alkalmazás saját adatbázisából.
 * Nincs automatikus felhasználólétrehozás, AD keresés és fallback.
 */
@Component
public class ActiveDirectoryLoginProvider implements AuthenticationProvider {
    private final AppUserRepository users;
    private final boolean enabled;
    private final String url;
    private final String domain;

    public ActiveDirectoryLoginProvider(AppUserRepository users,
            @Value("${nav.security.ad.enabled:false}") boolean enabled,
            @Value("${nav.security.ad.url:}") String url,
            @Value("${nav.security.ad.domain:}") String domain) {
        this.users = users;
        this.enabled = enabled;
        this.url = url;
        this.domain = domain;
        if (enabled && (!url.startsWith("ldaps://") || domain.isBlank())) {
            throw new IllegalStateException("AD hitelesítéshez LDAPS URL és tartomány kötelező.");
        }
    }

    @Override
    public Authentication authenticate(Authentication authentication) throws AuthenticationException {
        if (!(authentication.getDetails() instanceof SelectedLoginDetails details) || !details.isAd()) {
            throw new BadCredentialsException("Helytelen hitelesítési mód.");
        }
        if (!enabled) throw new BadCredentialsException("AD hitelesítés nem engedélyezett.");
        String username = authentication.getName();
        String password = authentication.getCredentials() == null ? "" : authentication.getCredentials().toString();
        // sAMAccountName jellegű login: ne lehessen másik AD-tartományra átirányítani a bindot.
        if (username == null || !username.matches("[A-Za-z0-9._-]{1,128}") || password.isEmpty())
            throw new BadCredentialsException("Sikertelen bejelentkezés.");
        AppUserEntity user = users.findByUsernameIgnoreCase(username)
                .orElseThrow(() -> new BadCredentialsException("Sikertelen bejelentkezés."));
        if (!"ACTIVE_DIRECTORY".equals(user.getAuthenticationProvider()) || !user.isEnabled()
                || user.getLockedUntil() != null && user.getLockedUntil().isAfter(LocalDateTime.now()))
            throw new BadCredentialsException("Sikertelen bejelentkezés.");

        Hashtable<String, Object> environment = new Hashtable<>();
        environment.put(Context.INITIAL_CONTEXT_FACTORY, "com.sun.jndi.ldap.LdapCtxFactory");
        environment.put(Context.PROVIDER_URL, url);
        environment.put(Context.SECURITY_AUTHENTICATION, "simple");
        environment.put(Context.SECURITY_PRINCIPAL, username + "@" + domain);
        environment.put(Context.SECURITY_CREDENTIALS, password);
        environment.put("com.sun.jndi.ldap.connect.timeout", "5000");
        environment.put("com.sun.jndi.ldap.read.timeout", "5000");
        DirContext directory = null;
        try {
            directory = new InitialDirContext(environment);
        } catch (NamingException ex) {
            throw new BadCredentialsException("AD hitelesítés sikertelen.", ex);
        } finally {
            if (directory != null) {
                try { directory.close(); } catch (NamingException ignored) { /* bind már lezárva */ }
            }
            environment.remove(Context.SECURITY_CREDENTIALS);
        }
        List<SimpleGrantedAuthority> roles = user.getRoles().stream()
                .map(role -> role.getRoleCode().startsWith("ROLE_")
                        ? role.getRoleCode() : "ROLE_" + role.getRoleCode())
                .map(SimpleGrantedAuthority::new).toList();
        UsernamePasswordAuthenticationToken result = UsernamePasswordAuthenticationToken.authenticated(
                user.getUsername(), null, roles);
        result.setDetails(authentication.getDetails());
        return result;
    }

    @Override
    public boolean supports(Class<?> authenticationType) {
        return UsernamePasswordAuthenticationToken.class.isAssignableFrom(authenticationType);
    }
}
