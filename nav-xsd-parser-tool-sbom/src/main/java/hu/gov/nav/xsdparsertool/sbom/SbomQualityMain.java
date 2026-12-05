package hu.gov.nav.xsdparsertool.sbom;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/** A komponensjegyzék ellenőrzése külső CVE-adatforrás használata nélkül. */
public final class SbomQualityMain {
    private static final ObjectMapper JSON = new ObjectMapper();

    private SbomQualityMain() {
    }

    public static void main(String[] args) throws Exception {
        if (args.length != 2) {
            throw new IllegalArgumentException("Használat: <sbom.json> <célkönyvtár>");
        }
        Path input = Path.of(args[0]).toAbsolutePath().normalize();
        Path output = Path.of(args[1]).toAbsolutePath().normalize();
        JsonNode bom = JSON.readTree(input.toFile());
        if (!"CycloneDX".equals(bom.path("bomFormat").asText())) {
            throw new IllegalArgumentException("A bemenet nem CycloneDX SBOM.");
        }
        Map<String, Set<String>> versions = new TreeMap<>();
        List<String> missingThirdPartyLicenses = new ArrayList<>();
        int internal = 0;
        int external = 0;
        int missingInternalLicenses = 0;
        for (JsonNode component : bom.path("components")) {
            String group = component.path("group").asText("");
            String name = component.path("name").asText("");
            String version = component.path("version").asText("");
            boolean own = group.equals("hu.gov.nav.xsdparsertool");
            if (own) {
                internal++;
            } else {
                external++;
            }
            if (component.path("licenses").isEmpty()) {
                if (own) {
                    missingInternalLicenses++;
                } else {
                    missingThirdPartyLicenses.add(group + ":" + name + ":" + version);
                }
            }
            versions.computeIfAbsent(group + ":" + name, unused -> new TreeSet<>()).add(version);
        }
        List<String> multipleVersions = new ArrayList<>();
        for (Map.Entry<String, Set<String>> entry : versions.entrySet()) {
            if (entry.getValue().size() > 1) {
                multipleVersions.add(entry.getKey() + " = " + String.join(", ", entry.getValue()));
            }
        }
        Files.createDirectories(output);
        StringBuilder report = new StringBuilder("# SBOM minőség- és licencellenőrzés\n\n");
        report.append("Ez a jelentés nem CVE-vizsgálat és nem jogi licencminősítés.\n\n")
                .append("- Saját modulok: ").append(internal).append("\n")
                .append("- Külső komponensek: ").append(external).append("\n")
                .append("- Licencadat nélküli saját modulok: ").append(missingInternalLicenses).append("\n")
                .append("- Licencadat nélküli külső komponensek: ").append(missingThirdPartyLicenses.size()).append("\n")
                .append("- Több verzióban szereplő függőségek: ").append(multipleVersions.size()).append("\n\n")
                .append("## Külső komponensek hiányzó licencadatai\n\n");
        if (missingThirdPartyLicenses.isEmpty()) {
            report.append("Nem található hiányzó licencadat.\n");
        } else {
            missingThirdPartyLicenses.forEach(item -> report.append("- ").append(item).append("\n"));
        }
        report.append("\n## Több verzióval rendelkező függőségek\n\n")
                .append("Ezek összesített Maven-reaktor szintű találatok; nem bizonyítanak futásidejű ütközést.\n\n");
        if (multipleVersions.isEmpty()) {
            report.append("Nincs találat.\n");
        } else {
            multipleVersions.forEach(item -> report.append("- ").append(item).append("\n"));
        }
        report.append("\n## Biztonsági vizsgálat\n\n")
                .append("A biztonsági állapot csak sikeres, friss adatbázissal végzett OWASP Dependency-Check futtatás után értékelhető.\n");
        Files.writeString(output.resolve("quality-report.md"), report.toString(), StandardCharsets.UTF_8);
        System.out.println("SBOM minőségjelentés elkészült: " + output.resolve("quality-report.md"));
    }
}
