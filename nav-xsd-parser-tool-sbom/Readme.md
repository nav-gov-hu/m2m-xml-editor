# NAV M2M XML Editor – SBOM és sérülékenységvizsgálat

## 1. Mi az SBOM, és melyik modul kezeli?

Az SBOM (*Software Bill of Materials*) a szoftverben felhasznált komponensek és függőségek géppel feldolgozható jegyzéke. A projekt `nav-xsd-parser-tool-sbom` modulja a CycloneDX által létrehozott BOM-ból készít kiegészítő komponens- és minőségjelentéseket. Az OWASP Dependency-Check külön elemzi a projekt függőségeit ismert sérülékenységek szempontjából; **nem az SBOM JSON fájlt olvassa be önálló sérülékenységvizsgálati bemenetként**, hanem Maven `aggregate` vizsgálatot végez.

Konfigurációs és futtató állományok:

| Elem | Feladat |
|---|---|
| `nav-xsd-parser-tool-sbom/pom.xml` | A riportkészítő/minőségellenőrző Java programok indítása (`exec-maven-plugin` 3.5.1) |
| `generate-sbom.cmd`, `generate-sbom.sh` | CycloneDX összesített BOM és a projekt saját SBOM-kimeneteinek generálása |
| `audit-sbom.cmd`, `audit-sbom.sh` | SBOM minőség-/licencellenőrzése, majd OWASP sérülékenységvizsgálat |
| Gyökér `pom.xml`, `security-audit` profil | OWASP Dependency-Check 13.0.0 konfigurációja |

**Fontos:** a `security-audit` profil nem része a normál Maven buildnek. A jelentések készítése és a sérülékenységvizsgálat két egymást követő, külön művelet.

## 2. Előfeltételek

- A projekthez megfelelő JDK (a projekt Java 17-alapú) és Maven.
- A gyökér `pom.xml`, valamennyi szükséges modul és a négy segédszkript.
- Az első futáshoz Maven pluginok és függőségek elérhetősége (internet vagy előre feltöltött vállalati Maven/Nexus tár és Maven cache).
- Online ellenőrzésnél a külső biztonsági adatforrások elérése; helyi ellenőrzésnél a belső Apache-on közzétett naprakész fájlok elérése.
- A proxy- és tanúsítványbeállításokat a Maven/JVM környezetében szükség szerint biztosítani kell. Titkot ne írjunk a `pom.xml` fájlba.

## 3. Használat: generálás és audit

### Windows

A projekt gyökérkönyvtárából:

```bat
:: 1. CycloneDX + projekt SBOM jelentések
generate-sbom.cmd

:: 2. Minőség-, licenc- és sérülékenységvizsgálat
audit-sbom.cmd
```

### Linux / macOS

```sh
./generate-sbom.sh
./audit-sbom.sh
```

Az `audit-sbom` szkript ellenőrzi a `target/sbom/sbom.json` meglétét; ha hiányzik, előbb futtatni kell a generálást. Az audit első fázisában a saját `SbomQualityMain` fut, utána a következő OWASP Maven goal:

```sh
mvn -Psecurity-audit org.owasp:dependency-check-maven:13.0.0:aggregate
```

A generáló szkript a CycloneDX `2.9.3:makeAggregateBom` goalt, majd a `SbomReportMain` programot futtatja. A `RELEASE` állomány első sora, ha létezik, megjelenik a saját SBOM-jelentés verzióadatai között; egyébként `development` az érték.

### Eredmények

| Kimenet | Tartalom |
|---|---|
| `target/bom.json` | CycloneDX nyers, aggregált BOM |
| `target/sbom/sbom.json` | A projekt saját, feldolgozott SBOM JSON állománya |
| `target/sbom/` | Egyéb saját SBOM/komponens-riportok |
| `target/sbom/quality-report.md` | Minőség- és licencellenőrzés, több verzióban előforduló komponensek |
| `target/sbom/security/dependency-check-report.html` | OWASP Dependency-Check ember által olvasható jelentés |
| `target/sbom/security/dependency-check-report.json` | OWASP Dependency-Check gépi feldolgozásra használható jelentés |

A `failBuildOnCVSS=11`, tehát a 0–10 skálájú CVSS-értékek önmagukban nem buktatják a buildet. 
A `failOnError=true` miatt az elemzés műszaki hibája viszont hibás futást eredményez. 
**A sikeres futás nem azonos a sérülékenységmentességgel; a megállapításokat értékelni kell.**

## 4. Internetes (online) használat

A projekt gyökér `pom.xml` fájljában a `security-audit` profil konfigurációja jelenleg az alábbi alapokat tartalmazza:

```xml
<configuration>
    <formats><format>HTML</format><format>JSON</format></formats>
    <outputDirectory>${maven.multiModuleProjectDirectory}/target/sbom/security</outputDirectory>
    <failOnError>true</failOnError>
    <failBuildOnCVSS>11</failBuildOnCVSS>
    <autoUpdate>true</autoUpdate>
</configuration>
```

### Eredeti, interneten elérhető URL-ek a `pom.xml` számára

Az alábbiak a külön beállítható, **eredeti publikus fájlforrások**. Az NVD két lehetséges online módját meg kell különböztetni:

| POM tulajdonság | Eredeti internetes cím / magyarázat |
|---|---|
| `nvdApiEndpoint` | `https://services.nvd.nist.gov/rest/json/cves/2.0` – a plugin alapértelmezett online NVD API-ja |
| `nvdDatafeedUrl` | `https://nvd.nist.gov/feeds/json/cve/2.0/nvdcve-2.0-{0}.json.gz` – az NVD hivatalos, fájlalapú JSON 2.0 feedjének **választható** publikus mintája; nincs alapértelmezésként beállítva |
| `hostedSuppressionsUrl` | `https://dependency-check.github.io/DependencyCheck/suppressions/publishedSuppressions.xml` |
| `retireJsUrl` | `https://raw.githubusercontent.com/Retirejs/retire.js/master/repository/jsrepository.json` |
| `knownExploitedUrl` | `https://www.cisa.gov/sites/default/files/feeds/known_exploited_vulnerabilities.json` |

Az NVD feedben a **`{0}` helyőrzőt változtatás nélkül kell hagyni**: a Dependency-Check behelyettesíti a szükséges évszámot vagy a frissítési feed nevét.

#### Online példa A – alapértelmezett NVD API (ajánlott, ha az API elérhető)

A `security-audit` profil `<configuration>` elemében az eredeti beállításai mellé opcionálisan, olvashatóság céljából megadhatók az eredeti URL-ek:

```xml
<!-- ONLINE: NVD API; az nvdDatafeedUrl szándékosan NINCS beállítva -->
<nvdApiEndpoint>https://services.nvd.nist.gov/rest/json/cves/2.0</nvdApiEndpoint>
<hostedSuppressionsEnabled>true</hostedSuppressionsEnabled>
<hostedSuppressionsUrl>https://dependency-check.github.io/DependencyCheck/suppressions/publishedSuppressions.xml</hostedSuppressionsUrl>
<retireJsAnalyzerEnabled>true</retireJsAnalyzerEnabled>
<retireJsUrl>https://raw.githubusercontent.com/Retirejs/retire.js/master/repository/jsrepository.json</retireJsUrl>
<knownExploitedEnabled>true</knownExploitedEnabled>
<knownExploitedUrl>https://www.cisa.gov/sites/default/files/feeds/known_exploited_vulnerabilities.json</knownExploitedUrl>
```

#### Online példa B – hivatalos NVD JSON 2.0 feed használata API helyett

Ha az NVD-t szintén fájlalapú feedről kívánjuk letölteni:

```xml
<!-- ONLINE: hivatalos NVD JSON 2.0 adatfeed -->
<nvdDatafeedUrl>https://nvd.nist.gov/feeds/json/cve/2.0/nvdcve-2.0-{0}.json.gz</nvdDatafeedUrl>
<hostedSuppressionsUrl>https://dependency-check.github.io/DependencyCheck/suppressions/publishedSuppressions.xml</hostedSuppressionsUrl>
<retireJsUrl>https://raw.githubusercontent.com/Retirejs/retire.js/master/repository/jsrepository.json</retireJsUrl>
<knownExploitedUrl>https://www.cisa.gov/sites/default/files/feeds/known_exploited_vulnerabilities.json</knownExploitedUrl>
```

**Figyelem:** az NVD hivatalos fájlfeedje átmenetileg elavult vagy lassan elérhető lehet. Alternatív, OWASP által közzétett cache-minta: `https://dependency-check.github.io/DependencyCheck_Builder/nvd_cache/nvdcve-{0}.json.gz` – ez **nem azonos** az NVD hivatalos állománynévsémájával.

## 5. Helyi mirror: mit és honnan kell letölteni?

Példa belső Apache-cím: **`http://localhost:7777/nvd/`**. Más gépről a `localhost` nem a szervert jelenti; ott a valós belső Apache-hostnevet kell használni.

### 5.1. Letöltési források és belső célok

| Adatok | Eredeti letöltési hely | Belső állomány / URL |
|---|---|---|
| NVD JSON 2.0 éves adatfeedek | `https://nvd.nist.gov/feeds/json/cve/2.0/nvdcve-2.0-YYYY.json.gz` | `/nvd/nvdcve-2.0-YYYY.json.gz` |
| NVD éves feed metadata | `https://nvd.nist.gov/feeds/json/cve/2.0/nvdcve-2.0-YYYY.meta` | `/nvd/nvdcve-2.0-YYYY.meta` |
| NVD modified + recent adatfeed | `https://nvd.nist.gov/feeds/json/cve/2.0/nvdcve-2.0-modified.json.gz`, illetve `...-recent.json.gz` | `/nvd/nvdcve-2.0-modified.json.gz`, `/nvd/nvdcve-2.0-recent.json.gz` |
| Modified + recent metadata | Ugyanott, `.meta` kiterjesztéssel | `/nvd/nvdcve-2.0-modified.meta`, `/nvd/nvdcve-2.0-recent.meta` |
| OWASP Hosted Suppressions | `https://dependency-check.github.io/DependencyCheck/suppressions/publishedSuppressions.xml` | `/nvd/suppressions/publishedSuppressions.xml` |
| RetireJS repository | `https://raw.githubusercontent.com/Retirejs/retire.js/master/repository/jsrepository.json` | `/nvd/retirejs/jsrepository.json` |
| CISA KEV | `https://www.cisa.gov/sites/default/files/feeds/known_exploited_vulnerabilities.json` | `/nvd/cisa/known_exploited_vulnerabilities.json` |

Az NVD adatokhoz az **összes releváns év** `.json.gz` és `.meta` fájlját le kell tölteni. 2026-ban ez például 2002–2026 + `modified` és `recent` kategóriánként 2 fájlt, összesen **54 fájlt** jelent. **2027-től az új év fájljait is fel kell venni**, tehát nem szabad véglegesen 2026-ig rögzíteni a szinkronizálást. A forrásfájlokat a belső mirroron eredeti névvel kell publikálni. A `.gz` állományokat ne csomagoljuk ki.

### 5.2. Apache könyvtárszerkezet

```text
Apache DocumentRoot/
└── nvd/
    ├── nvdcve-2.0-2002.json.gz
    ├── nvdcve-2.0-2002.meta
    ├── ...
    ├── nvdcve-2.0-2026.json.gz
    ├── nvdcve-2.0-2026.meta
    ├── nvdcve-2.0-modified.json.gz
    ├── nvdcve-2.0-modified.meta
    ├── nvdcve-2.0-recent.json.gz
    ├── nvdcve-2.0-recent.meta
    ├── suppressions/
    │   └── publishedSuppressions.xml
    ├── retirejs/
    │   └── jsrepository.json
    └── cisa/
        └── known_exploited_vulnerabilities.json
```

### 5.3. Példa PowerShell letöltőszkript a mirror előállításához

A következő mintát **internettel rendelkező gépen** futtasd, amely a mirror tartalmának előkészítésére szolgál. A célmappát az Apache tényleges DocumentRoot-jához igazítsd. A fájlok először ideiglenes `.download` néven érkeznek, majd sikeres letöltés után kerülnek a végleges helyükre; a teljes kör helyességét a publikálás előtt ellenőrizni kell.

```powershell
$destination = 'C:\Apache24\htdocs\nvd'  # igazítsd a saját Apache DocumentRoot-hoz
$year = (Get-Date).Year
$years = 2002..$year
$feedNames = @($years | ForEach-Object { "$_" }) + @('modified', 'recent')

function Save-MirrorFile([string]$url, [string]$relativePath) {
    $target = Join-Path $destination $relativePath
    $folder = Split-Path -Parent $target
    New-Item -ItemType Directory -Force -Path $folder | Out-Null
    $temporary = "$target.download"
    try {
        Invoke-WebRequest -Uri $url -OutFile $temporary -ErrorAction Stop
        if ((Get-Item $temporary).Length -eq 0) { throw "Üres fájl: $url" }
        Move-Item -Force -Path $temporary -Destination $target
        Write-Host "OK: $relativePath"
    }
    catch {
        Remove-Item -Force -ErrorAction SilentlyContinue $temporary
        throw "Letöltési hiba: $url / $($_.Exception.Message)"
    }
}

foreach ($name in $feedNames) {
    $base = "https://nvd.nist.gov/feeds/json/cve/2.0/nvdcve-2.0-$name"
    Save-MirrorFile "$base.json.gz" "nvdcve-2.0-$name.json.gz"
    Save-MirrorFile "$base.meta" "nvdcve-2.0-$name.meta"
}

Save-MirrorFile `
    'https://dependency-check.github.io/DependencyCheck/suppressions/publishedSuppressions.xml' `
    'suppressions/publishedSuppressions.xml'
Save-MirrorFile `
    'https://raw.githubusercontent.com/Retirejs/retire.js/master/repository/jsrepository.json' `
    'retirejs/jsrepository.json'
Save-MirrorFile `
    'https://www.cisa.gov/sites/default/files/feeds/known_exploited_vulnerabilities.json' `
    'cisa/known_exploited_vulnerabilities.json'
```

**Megjegyzés:** a fenti program mindent újra letölt; nagy mennyiségű éves NVD-adatnál célszerű feltételes HTTP-kéréseket, a metadata alapján végzett ellenőrzést és átvitel utáni integritásellenőrzést hozzáadni. A metadata és a JSON fájloknak összetartozó verzióból kell származniuk. Hibás vagy hiányos mirrorból ne induljon megfelelőségi audit.

## 6. Helyi POM-konfiguráció

A **projekt gyökér** `pom.xml` fájljában, a `<profiles>` / `<profile><id>security-audit</id>` / OWASP `dependency-check-maven` plugin `<configuration>` elemében a 4. fejezetben szereplő online URL-ek helyett a helyi címeket kell megadni.

**A következő blokk a meglévő `<configuration>` belsejébe illesztendő; nem újabb `<configuration>` elem:**

```xml
<!-- HELYI Apache mirror -->
<nvdDatafeedUrl>http://localhost:7777/nvd/nvdcve-2.0-{0}.json.gz</nvdDatafeedUrl>
<hostedSuppressionsEnabled>true</hostedSuppressionsEnabled>
<hostedSuppressionsUrl>http://localhost:7777/nvd/suppressions/publishedSuppressions.xml</hostedSuppressionsUrl>
<retireJsAnalyzerEnabled>true</retireJsAnalyzerEnabled>
<retireJsUrl>http://localhost:7777/nvd/retirejs/jsrepository.json</retireJsUrl>
<knownExploitedEnabled>true</knownExploitedEnabled>
<knownExploitedUrl>http://localhost:7777/nvd/cisa/known_exploited_vulnerabilities.json</knownExploitedUrl>
```

A teljes `security-audit` plugin-konfiguráció ilyen lehet (a többi gyökér-POM beállítás változatlan):

```xml
<plugin>
    <groupId>org.owasp</groupId>
    <artifactId>dependency-check-maven</artifactId>
    <version>13.0.0</version>
    <configuration>
        <formats>
            <format>HTML</format>
            <format>JSON</format>
        </formats>
        <outputDirectory>${maven.multiModuleProjectDirectory}/target/sbom/security</outputDirectory>
        <failOnError>true</failOnError>
        <failBuildOnCVSS>11</failBuildOnCVSS>
        <autoUpdate>true</autoUpdate>
        <!-- Az eredeti publikus értékek a 4. fejezetben szerepelnek. -->
        <nvdDatafeedUrl>http://localhost:7777/nvd/nvdcve-2.0-{0}.json.gz</nvdDatafeedUrl>
        <hostedSuppressionsEnabled>true</hostedSuppressionsEnabled>
        <hostedSuppressionsUrl>http://localhost:7777/nvd/suppressions/publishedSuppressions.xml</hostedSuppressionsUrl>
        <retireJsAnalyzerEnabled>true</retireJsAnalyzerEnabled>
        <retireJsUrl>http://localhost:7777/nvd/retirejs/jsrepository.json</retireJsUrl>
        <knownExploitedEnabled>true</knownExploitedEnabled>
        <knownExploitedUrl>http://localhost:7777/nvd/cisa/known_exploited_vulnerabilities.json</knownExploitedUrl>
    </configuration>
</plugin>
```

Az NVD/RetireJS/Suppressions/CISA adatforrásokat teljesen zárt környezetben előre biztosítani kell belül elérhető webszerveren.

### Külső API-k kezelése teljesen izolált környezetben

Az NVD + Suppressions + RetireJS + CISA helyi URL-ek **önmagukban nem garantálják** az internetmentességet.
Más elemzők (különösen az OSS Index), verzióellenőrzés és függőségek feloldása további hálózati hívásokat végezhetnek.
Ha a követelmény valóban az, hogy a futó audit egyáltalán ne lépjen ki az internetre, az aktív funkciókat át kell tekinteni, és szükség szerint az alábbi beállítások használhatók:

```xml
<!-- Csak igazoltan teljes, izolált üzemben használd! -->
<ossIndexAnalyzerEnabled>false</ossIndexAnalyzerEnabled>
<versionCheckEnabled>false</versionCheckEnabled>
<!-- A többi aktív, hálózatot használó analizátort is ellenőrizni kell. -->
```

A letiltott analizátorok lefedettséget csökkenthetnek. 
Az OSS Index kikapcsolása például a Sonatype által biztosított plusz sérülékenység-adatok kiesésével jár. 
Ha a Maven artefaktumok és pluginek már a lokális Maven-cache-ben vagy belső Nexusban megtalálhatók, a Maven `-o` kapcsolója segítségével külön ellenőrizhető az offline futás. 
A `-o` **nem** helyettesíti a Dependency-Check adatforrásainak frissítését.

## 7. A helyi mirror ellenőrzése

A böngészőből vagy PowerShellből az alábbi belső fájloknak HTTP 200 válasszal elérhetőnek kell lenniük:

```powershell
$base = 'http://localhost:7777/nvd'
$checks = @(
    "$base/nvdcve-2.0-2002.json.gz",
    "$base/nvdcve-2.0-2002.meta",
    "$base/nvdcve-2.0-modified.json.gz",
    "$base/nvdcve-2.0-modified.meta",
    "$base/suppressions/publishedSuppressions.xml",
    "$base/retirejs/jsrepository.json",
    "$base/cisa/known_exploited_vulnerabilities.json"
)
foreach ($url in $checks) {
    try {
        $response = Invoke-WebRequest -Uri $url -Method Head -UseBasicParsing -ErrorAction Stop
        Write-Host "OK $($response.StatusCode): $url"
    }
    catch { Write-Warning "HIBÁS: $url - $($_.Exception.Message)" }
}
```

Ez csak elérhetőségi próba;
a fájlokat **érvényes JSON/XML/gzip és összetartozó metadata** szempontjából is ellenőrizni kell. Ha a kiszolgáló nem támogatja a HEAD kérést, GET-kéréssel próbáld. 
A RetireJS fájlnév maradjon `jsrepository.json`.

A tényleges audit után ellenőrizendő:

1. Az OWASP naplóban az NVD letöltések **sikeres feldolgozása** (a `Download Started` önmagában még nem siker).
2. A `target/sbom/security/dependency-check-report.html` és `.json` létrejötte.
3. Az adatbázis-frissítés és a többi adatforrás hibátlan elérése.
4. A riportban szereplő sérülékenységek, elnyomások és az adatok frissessége.

## 8. Hová kerülnek az NVD adatok futás közben?

Az OWASP Dependency-Check a letöltött adatokat a **saját helyi sérülékenységi adatbázisába** dolgozza be. 
Ez különálló az alkalmazás H2/Oracle adatbázisától. A Maven plugin dokumentált alapértelmezett adatkönyvtára:

```text
~/.m2/repository/org/owasp/dependency-check-data/
```

Ha külön, jól kezelhető cache-könyvtárat szeretnénk, a plugin konfigurációjába felvehető:

```xml
<dataDirectory>C:/NAV/dependency-check-data</dataDirectory>
```

Az első betöltés lehet hosszabb; a következő futások a helyi adatbázist használják és frissítik. 
Üzemeltetéskor ezt a cache-t a tükrözött **forrásfájloktól külön** kell kezelni, és a rendszeres frissítést biztosítani kell.

## 9. Frissítési és üzemeltetési javaslat

- **NVD `modified` és `recent`, valamint a metadata:** legalább naponta, lehetőség szerint gyakrabban a helyi üzemeltetési elvárásnak megfelelően.
- **OWASP Hosted Suppressions:** rendszeresen, célszerűen naponta.
- **RetireJS repository:** rendszeresen, célszerűen naponta.
- **CISA KEV:** rendszeresen, célszerűen naponta.
- **NVD éves feedek:** kezdeti teljes betöltéskor mindegyik, utána az adott forrás változásai szerint; új naptári évben új éves feed.
- **Sikeres frissítés ellenőrzése:** HTTP-státusz, fájlméret, tartalomvalidálás, naplózás; sikertelen frissítésnél a korábbi teljes állomány maradjon meg, és legyen riasztás.
- **Frissítési bizonyíték:** a letöltés dátuma, forrás URL-je és a fájl SHA-256 lenyomata kerüljön naplóba.
- **Hálózati védelem:** a belső Apache lehetőleg csak megbízható belső hálózaton legyen elérhető. Ne tegyük véletlenül nyilvánossá a mirror tartalmát.

A mirror **nem** automatikus frissítő szolgáltatás: az Apache kiszolgálja a fájlokat, a letöltést/frissítést külön ütemezett folyamat végzi.
e frissességét és a logokat |

## 10. Hivatalos források

- [OWASP Dependency-Check Maven plugin konfiguráció](https://dependency-check.github.io/DependencyCheck/dependency-check-maven/configuration.html)
- [OWASP Dependency-Check Maven plugin használat](https://dependency-check.github.io/DependencyCheck/dependency-check-maven/index.html)
- [OWASP Dependency-Check: külső erőforrások tükrözése](https://dependency-check.github.io/DependencyCheck/data/mirrornvd.html)
- [OWASP Dependency-Check: távoli adatforrások](https://dependency-check.github.io/DependencyCheck/data/index.html)
- [NVD JSON 2.0 adatfeedek](https://nvd.nist.gov/vuln/data-feeds#divJson20Feeds)
- [OWASP Hosted Suppressions XML](https://dependency-check.github.io/DependencyCheck/suppressions/publishedSuppressions.xml)
- [RetireJS repository JSON](https://raw.githubusercontent.com/Retirejs/retire.js/master/repository/jsrepository.json)
- [CISA Known Exploited Vulnerabilities JSON](https://www.cisa.gov/sites/default/files/feeds/known_exploited_vulnerabilities.json)

---
