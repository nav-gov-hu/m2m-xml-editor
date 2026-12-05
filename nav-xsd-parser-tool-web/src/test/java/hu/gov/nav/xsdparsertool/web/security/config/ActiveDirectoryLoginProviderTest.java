package hu.gov.nav.xsdparsertool.web.security.config;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

import hu.gov.nav.xsdparsertool.web.security.entity.AppUserEntity;
import hu.gov.nav.xsdparsertool.web.security.repository.AppUserRepository;

/** A kiválasztott hitelesítési mód és a felhasználó hozzárendelésének regressziós ellenőrzése. */
class ActiveDirectoryLoginProviderTest {

    @Test
    void adRequestCannotAuthenticateWithLocalUser() {
        AppUserRepository users = mock(AppUserRepository.class);
        AppUserEntity local = new AppUserEntity();
        local.setUsername("localuser");
        local.setAuthenticationProvider("LOCAL");
        when(users.findByUsernameIgnoreCase("localuser")).thenReturn(Optional.of(local));
        ActiveDirectoryLoginProvider provider = new ActiveDirectoryLoginProvider(
                users, true, "ldaps://directory.example.local:636", "example.local");
        assertThrows(BadCredentialsException.class,
                () -> provider.authenticate(login("localuser", "secret", "ACTIVE_DIRECTORY")));
    }

    @Test
    void localRequestCannotEnterAdProvider() {
        AppUserRepository users = mock(AppUserRepository.class);
        ActiveDirectoryLoginProvider provider = new ActiveDirectoryLoginProvider(
                users, true, "ldaps://directory.example.local:636", "example.local");
        assertThrows(BadCredentialsException.class,
                () -> provider.authenticate(login("aduser", "secret", "LOCAL")));
    }

    @Test
    void disabledAdCannotAuthenticate() {
        ActiveDirectoryLoginProvider provider = new ActiveDirectoryLoginProvider(
                mock(AppUserRepository.class), false, "", "");
        assertThrows(BadCredentialsException.class,
                () -> provider.authenticate(login("aduser", "secret", "ACTIVE_DIRECTORY")));
    }

    private static UsernamePasswordAuthenticationToken login(String username, String password, String method) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setParameter("authenticationProvider", method);
        UsernamePasswordAuthenticationToken token =
                UsernamePasswordAuthenticationToken.unauthenticated(username, password);
        token.setDetails(new SelectedLoginDetails(request));
        return token;
    }
}
