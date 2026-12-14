# Design „Schlosspark“

Einheitliches Aussehen für alle Seiten der Hotelverwaltung Sparrenhof.
Vorbild: moderne Schlosshotels (u. a. Ashford Castle, Schlosshotel Münchhausen, Schloss Lieser).
Grundlage ist das Vaadin-Theme **Aura**. Unsere Anpassungen stehen nur in
`src/main/resources/META-INF/resources/styles.css`.

## Was automatisch gilt (nichts tun)

Alle Vaadin-Bausteine übernehmen das Design von selbst: Buttons, Felder, Menü, Grid, Dialoge.

| Was | Wert |
|---|---|
| Hauptfarbe (Buttons, aktives Menü) | Waldgrün `#2f4a35` |
| Hintergrund | Pergament `#f5f0e4` |
| Gold (feine Linien) | `#a88860` |
| Schrift Text | Source Sans 3 |
| Schrift Überschriften `H1`–`H3` | Cormorant Garamond |
| Buttons | fast eckig, Großbuchstaben |

## Regeln

1. **Keine Farben, Schriften oder Rahmen im Java-Code.** Also kein `getStyle().set("color", ...)`.
   Layout-Angaben wie `gap` oder `margin` sind erlaubt.
2. **Status anzeigen** (z. B. gereinigt, gesperrt, belegt): Vaadin-`Badge` statt eigenem `Span`.
3. **Kästen und Karten**: Vaadin-`Card` statt `Div` mit Rahmen.
4. **Farbiger oder grauer Text**: eine Klasse aus der Tabelle unten.
5. **Fotos** nur auf Login und Startseiten. Arbeitsseiten mit Tabellen bleiben ohne Bild.
6. **Neue Klassen** nur in `styles.css` und nach Absprache mit Simon.

## Klassen aus styles.css

| Klasse | Wofür | Beispiel |
|---|---|---|
| `nebentext` | grauer, kleiner Hinweistext | `hinweis.addClassName("nebentext");` |
| `warntext` | orange Warnung | `hinweis.addClassName("warntext");` |
| `fehlertext` | roter Fehlerhinweis | `hinweis.addClassName("fehlertext");` |
| `gesamtkosten` | große Geldsumme in Textschrift, fett | siehe `kosten/KostenView` |
| `datenliste` | zwei Spalten „Beschriftung – Wert“ | `daten.addClassName("datenliste");` |
| `titelbild` | Foto der Sparrenburg als Hintergrund | siehe `LoginView` |
| `bildnachweis` | Pflichtangabe zum Foto | siehe `LoginView` |
| `aura-surface-solid` | heller Kasten (fertige Aura-Klasse) | siehe `LoginView` |
| `eyebrow` | kleine goldene Überschrift über einem Titel | siehe `design/HotelseiteView` |
| `zimmer-raster`, `zimmerkarte` | Karten mit Foto in drei Spalten | siehe `design/HotelseiteView` |
| `auswahl`, `gewaehlt`, `ohne-preis` | anklickbare Karten, gewählte grün umrandet | siehe `zimmersuche/ZimmerkategorienView` |
| `begruessung` | Begrüßung auf Foto (Startseite Verwaltung) | siehe `startseite/MitarbeiterStartView` |
| `kennzahlen` | Reihe von Kennzahlen-Karten nebeneinander, bricht bei wenig Platz um | siehe `statistik/StatistikView` |
| `kennzahl` | `Card` mit großer grüner Zahl als Titel, dazu `eyebrow` und `nebentext` | `karte.addClassName("kennzahl");` |
| `diagramm` | heller Kasten mit Goldkante um das Diagramm, feste Höhe 420px | siehe `statistik/StatistikDiagrammAnsicht` |

Automatisch, ohne Klasse: Seitentitel `H2` (grün mit Goldlinie), Tabellen (`Grid`), Seitenleiste und Kopfzeile.

## Diagramm der Statistik (UC31)

Die Statistik-Seite zeichnet das Diagramm mit **Chart.js** (`src/main/frontend/statistik-diagramm.js`),
als Balken oder Linie. Die Farben liest das Skript aus den CSS-Variablen des Designs, im Skript stehen
sie nur als Ersatzwerte. Das PDF (UC32) nutzt weiterhin JFreeChart mit eigenen Farben.

## Bausteine im Paket `design`

| Klasse | Wofür |
|---|---|
| `HotelseiteView` | Startseite der Hotel-Website (`/hotel`), erste Seite für Besucher und Gäste |
| `WebsiteKopf` | Navigation der Website mit „Anmelden“ (Vaadin `LoginOverlay`) |
| `Fusszeile` | Fußzeile der Website mit Adresse und Bildnachweis |
| `Schrittleiste` | „1 Zeitraum · 2 Zimmer wählen · 3 Ihre Daten · 4 Bestätigen“: `add(new Schrittleiste(2));` |

## Beispiele

```java
// Status als Badge. Die Farbe kommt aus der Variante.
Badge status = new Badge("gesperrt");
status.addThemeVariants(BadgeVariant.ERROR);     // SUCCESS = grün, WARNING = orange, ERROR = rot

// Karte statt Div mit Rahmen
Card karte = new Card();
karte.add(new Span("Zimmer 204"));
```

## Was jeder in seinen Use Cases anpassen muss

Stand 09.12.2026 auf `main`. Zeilennummern können sich verschieben.
Alle bekommen von Simon eine Anleitung mit fertigem Code (Ordner `Design-Uebergabe`).

| Person | Datei | Was |
|---|---|---|
| Fynn | `buchung/ui/BuchungAendernView.java:90` | Farbe → `warntext` |
| Ben | `gast/ui/AufenthaltshistorieView.java:75, 153, 165–170` | Raster → `datenliste`, Farbe → `nebentext`, Kennzeichen → `Badge` |
| Ben | `gast/ui/GastBearbeitenView.java:71` | Farbe → `warntext` |
| Ben | `gast/ui/EmailVergebenDialog.java:72` | Kasten → `Card` |
| Ben | `rezeption/ui/CheckinView.java` (95, 167, 186–197, 251, 260) | Farben → `nebentext`, Karte → `Card`, Status → `Badge` |
| Ben | `rezeption/ui/CheckoutView.java` (86, 173, 202, 255, 264) | wie CheckinView |
| Ben | `rezeption/ui/CheckinDialog.java` (33, 65, 79) | Raster → `datenliste`, Farben → `warntext`/`nebentext` |
| Ben | `rezeption/ui/CheckoutDialog.java` (56, 73, 81, 98, 104, 117, 153) | Raster → `datenliste`, Farben → Klassen |
| Giuliano | `zimmerstatus/ui/Anzeige.java` (23 `GRAU`, 58, 61, 101) | Farben → `nebentext`, Kasten → `Card`, Status → `Badge` |
| Giuliano | `zimmerstatus/ui/ZimmerreinigungView.java` (77, 86, 89, 102, 172) | Farben → `nebentext`, Karte → `Card` |
| Giuliano | `zimmerstatus/ui/SperrenDialog.java:52`, `ZimmerDetailDialog.java:65`, `ZimmerstatusView.java:44` | Farben → `warntext`/`nebentext` |
| Lukas | `statistik/StatistikView` | erledigt (`1rem`, Kennzahlen-Karten, Diagramm mit Chart.js) |
| Lukas | `zimmersuche/*`, `gaesteportal/ZimmerBuchenView` | erledigt (PR #53: Schrittleiste, Zimmerfotos, Personen-Regel) |
| Philipp | `startseite/MitarbeiterStartView` | per Patch von Simon (Foto-Begrüßung) |
| Leonard | `gaesteportal/*` | nichts nötig, Rahmen und Navigation kommen aus Simons Pull Request |

## Fotos

| Datei | Quelle | Lizenz |
|---|---|---|
| `images/sparrenburg.jpg` | [Wikimedia Commons, Ub12vow](https://commons.wikimedia.org/wiki/File:Bielefeld_Sparrenburg_Bergfried_2012.jpg) | CC BY-SA 3.0, Namensnennung Pflicht (Klasse `bildnachweis`) |
| `images/sparrenburg-winter.jpg` | [Wikimedia Commons, GZagatta](https://commons.wikimedia.org/wiki/File:Blick_auf_die_Sparrenburg_im_Winter.jpg) | CC BY-SA 4.0, Namensnennung in der Fußzeile |
| `images/Zimmerfotos/<klasse>-<belegung>.jpg` | von der Gruppe bereitgestellt (9 Bilder) | – |

Schriften in `fonts/`: kostenlos unter der SIL Open Font License, Lizenztexte liegen daneben.
