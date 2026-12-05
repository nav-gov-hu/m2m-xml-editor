package hu.gov.nav.xsdparsertool.sbom;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** CycloneDX-komponenslista megjelenítése magyar nyelvű auditriportban. */
public final class SbomReportMain {

    private static final ObjectMapper JSON = new ObjectMapper();

    private SbomReportMain() {
    }

    public static void main(String[] args) throws IOException {
        if (args.length != 3) {
            throw new IllegalArgumentException("Használat: <bom.json> <célkönyvtár> <teljes release>");
        }
        Path source = Path.of(args[0]).toAbsolutePath().normalize();
        Path output = Path.of(args[1]).toAbsolutePath().normalize();
        if (!Files.isRegularFile(source)) {
            throw new IOException("Hiányzik a CycloneDX BOM: " + source);
        }
        JsonNode bom = JSON.readTree(source.toFile());
        if (!"CycloneDX".equals(bom.path("bomFormat").asText())) {
            throw new IOException("Nem CycloneDX formátumú a bemeneti JSON.");
        }
        List<Component> components = new ArrayList<>();
        for (JsonNode item : bom.path("components")) {
            String licenses = licenses(item.path("licenses"));
            components.add(new Component(
                    value(item, "group"), value(item, "name"), value(item, "version"),
                    value(item, "type"), value(item, "scope"), licenses,
                    value(item, "purl")));
        }
        components.sort(Comparator.comparing(Component::group).thenComparing(Component::name)
                .thenComparing(Component::version));
        Files.createDirectories(output);
        Files.copy(source, output.resolve("sbom.json"), StandardCopyOption.REPLACE_EXISTING);
        Path xml = source.resolveSibling("bom.xml");
        if (Files.isRegularFile(xml)) {
            Files.copy(xml, output.resolve("sbom.xml"), StandardCopyOption.REPLACE_EXISTING);
        }
        StringBuilder csv = new StringBuilder("Csoport;Komponens;Verzió;Típus;Hatókör;Licenc;PURL\r\n");
        StringBuilder rows = new StringBuilder();
        for (Component c : components) {
            for (String value : List.of(c.group(), c.name(), c.version(), c.type(),
                    c.scope(), c.licenses(), c.purl())) {
                csv.append(csv(value)).append(';');
            }
            csv.setLength(csv.length() - 1);
            csv.append("\r\n");
            rows.append("<tr>");
            for (String value : List.of(c.group(), c.name(), c.version(), c.type(),
                    c.scope(), c.licenses(), c.purl())) {
                rows.append("<td>").append(html(value)).append("</td>");
            }
            rows.append("</tr>\n");
        }
        Files.writeString(output.resolve("components.csv"), "\uFEFF" + csv, StandardCharsets.UTF_8);
        String page = "<!doctype html><html lang=\"hu\"><head><meta charset=\"utf-8\">"
                + "<meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">"
                + "<title>Komponensjegyzék</title><style>body{font-family:system-ui,sans-serif;margin:2rem;"
                + "color:#1f2937}table{border-collapse:collapse;width:100%}th,td{padding:.5rem;"
                + "border-bottom:1px solid #d1d5db;text-align:left;overflow-wrap:anywhere}"
                + "th{background:#eef2f7}table{font-size:.85rem}p{max-width:75rem}</style></head><body>"
                + "<h1>NAV M2M XML Editor – komponensjegyzék</h1><p>Release: " + html(args[2])
                + " · Komponensek száma: " + components.size() + "</p>"
                + "<p>A lista a Maven-reaktor CycloneDX függőségeit tartalmazza. "
                + "Nem teljes frontend-/operációsrendszer-leltár, nem CVE-vizsgálat és nem licencjogi minősítés. "
                + "Az üres licencmező nem jelent licencmentességet.</p>"
                + "<table><thead><tr><th>Csoport</th><th>Komponens</th><th>Verzió</th>"
                + "<th>Típus</th><th>Hatókör</th><th>Licenc</th><th>PURL</th></tr></thead><tbody>"
                + rows + "</tbody></table></body></html>";
        Files.writeString(output.resolve("components.html"), page, StandardCharsets.UTF_8);
        System.out.println("Komponensriport elkészült: " + output + " (" + components.size() + " komponens)");
    }

    private static String value(JsonNode node, String property) {
        return node.path(property).asText("");
    }

    private static String licenses(JsonNode items) {
        List<String> result = new ArrayList<>();
        for (JsonNode license : items) {
            JsonNode entry = license.path("license");
            String id = value(entry, "id");
            String name = value(entry, "name");
            if (!id.isBlank() || !name.isBlank()) {
                result.add(id.isBlank() ? name : id);
            } else if (license.has("expression")) {
                result.add(value(license, "expression"));
            }
        }
        return String.join(", ", result);
    }

    private static String csv(String s) {
        return "\"" + s.replace("\"", "\"\"") + "\"";
    }

    private static String html(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;")
                .replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&#39;");
    }

    private record Component(String group, String name, String version, String type,
                             String scope, String licenses, String purl) {
    }
}
