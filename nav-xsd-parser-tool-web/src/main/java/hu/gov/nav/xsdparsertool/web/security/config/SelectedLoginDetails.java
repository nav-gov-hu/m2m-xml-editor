package hu.gov.nav.xsdparsertool.web.security.config;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.web.authentication.WebAuthenticationDetails;

/** A bejelentkezési űrlapon kiválasztott hitelesítési csatorna. */
public final class SelectedLoginDetails extends WebAuthenticationDetails {
    private final String provider;

    public SelectedLoginDetails(HttpServletRequest request) {
        super(request);
        this.provider = request.getParameter("authenticationProvider");
    }

    public boolean isLocal() { return "LOCAL".equals(provider); }
    public boolean isAd() { return "ACTIVE_DIRECTORY".equals(provider); }
}
