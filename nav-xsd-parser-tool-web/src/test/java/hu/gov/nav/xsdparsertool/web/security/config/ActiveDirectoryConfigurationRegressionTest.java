package hu.gov.nav.xsdparsertool.web.security.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

import hu.gov.nav.xsdparsertool.web.security.SecurityModeProperties;
import hu.gov.nav.xsdparsertool.web.security.api.SecurityController;
import hu.gov.nav.xsdparsertool.web.systemconfig.service.ConfigurationCatalog;

/** A bejelentkezési fülek és az AD konfigurációs kulcsok regressziós ellenőrzése. */
class ActiveDirectoryConfigurationRegressionTest {

    @Test
    void allAdKeysArePersistedAsBootstrapSettings() {
        Map<String, ConfigurationCatalog.Spec> adProperties = ConfigurationCatalog.ITEMS.stream()
                .filter(spec -> spec.key().startsWith("nav.security.ad."))
                .collect(Collectors.toMap(ConfigurationCatalog.Spec::key, spec -> spec));

        assertEquals(3, adProperties.size());
        assertEquals("false", adProperties.get("nav.security.ad.enabled").defaultValue());
        assertEquals("", adProperties.get("nav.security.ad.url").defaultValue());
        assertEquals("", adProperties.get("nav.security.ad.domain").defaultValue());
        assertTrue(adProperties.values().stream().allMatch(spec -> "BOOTSTRAP".equals(spec.storage())));
        assertTrue(adProperties.values().stream().allMatch(ConfigurationCatalog.Spec::restartRequired));
    }

    @Test
    void publicModeEndpointReflectsConfiguredAdFlag() {
        SecurityModeProperties mode = new SecurityModeProperties("MULTI_USER", "local-user");
        mode.validate();
        assertTrue((Boolean) new SecurityController(mode, true).mode().get("activeDirectoryEnabled"));
        assertFalse((Boolean) new SecurityController(mode, false).mode().get("activeDirectoryEnabled"));
    }
}
