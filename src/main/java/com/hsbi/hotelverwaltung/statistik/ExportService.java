// Lukas
package com.hsbi.hotelverwaltung.statistik;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

// Autor: DogaHSBI (Lukas Pohlmann)
// Erzeugt aus einer angezeigten Auswertung eine Datei. Gehört zu UC32 ExportiereAuswertung.
// Im Kopf jeder Datei stehen Zeitraum, Filter und Erstellungsdatum (Schritt 4).
@Service
public class ExportService {

    private static final DateTimeFormatter ZEITPUNKT = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");

    // Maße der PDF-Seite in Punkten.
    private static final float RAND = 40;
    private static final float ERSTE_SPALTE = 90;
    private static final float ZEILENHOEHE = 15;

    private final StatistikDiagramm diagramm;

    public ExportService(StatistikDiagramm diagramm) {
        this.diagramm = diagramm;
    }

    // Bekommt: die angezeigte Statistik, das Format und den Zeitpunkt der Erstellung.
    // Gibt zurück: den Inhalt der Datei.
    // Wirft eine ExportException, wenn das Erzeugen fehlschlägt (E1). Dann gibt es keine Datei.
    public byte[] exportiere(Statistik statistik, Exportformat format, LocalDateTime erstellt) {
        try {
            return switch (format) {
                case PDF -> pdf(statistik, erstellt);
                case CSV -> csv(statistik, erstellt);
                case EXCEL -> excel(statistik, erstellt);
            };
        } catch (IOException | RuntimeException fehler) {
            throw new ExportException("Die Datei (" + format.getBezeichnung() + ") konnte nicht erzeugt werden.",
                    fehler);
        }
    }

    // Z. B. "umsatz_2026-11-01_2026-11-30.pdf".
    public String dateiname(Statistik statistik, Exportformat format) {
        return statistik.art().name().toLowerCase() + "_" + statistik.von() + "_" + statistik.bis()
                + "." + format.getEndung();
    }

    private List<String> kopf(Statistik statistik, LocalDateTime erstellt) {
        return List.of("Zeitraum: " + statistik.zeitraumText(),
                statistik.filterText(),
                "Erstellt am: " + erstellt.format(ZEITPUNKT));
    }

    // Alle Zeilen der Tabelle, die Gesamtzeile zuletzt.
    private List<Statistik.Zeile> alleZeilen(Statistik statistik) {
        List<Statistik.Zeile> zeilen = new ArrayList<>(statistik.zeilen());
        zeilen.add(statistik.gesamt());
        return zeilen;
    }

    // CSV mit Semikolon und Dezimalkomma, so öffnet ein deutsches Excel die Datei richtig.
    private byte[] csv(Statistik statistik, LocalDateTime erstellt) {
        StringBuilder text = new StringBuilder();
        // Unsichtbares Zeichen am Anfang (BOM): Excel erkennt daran UTF-8 und zeigt Umlaute richtig.
        text.append('﻿');
        text.append(statistik.art().getBezeichnung()).append("\r\n");
        for (String zeile : kopf(statistik, erstellt)) {
            text.append(zeile).append("\r\n");
        }
        text.append("\r\nZeitraum");
        for (Statistik.Spalte spalte : statistik.spalten()) {
            text.append(';').append(spalte.titel()).append(switch (spalte.einheit()) {
                case EURO -> " (EUR)";
                case PROZENT -> " (%)";
                case ANZAHL -> "";
            });
        }
        text.append("\r\n");
        for (Statistik.Zeile zeile : alleZeilen(statistik)) {
            text.append(zeile.zeitraum());
            zeile.werte().forEach(wert -> text.append(';').append(wert.toPlainString().replace('.', ',')));
            text.append("\r\n");
        }
        return text.toString().getBytes(StandardCharsets.UTF_8);
    }

    // Excel: Die Werte stehen als echte Zahlen in den Zellen, man kann damit weiterrechnen.
    private byte[] excel(Statistik statistik, LocalDateTime erstellt) throws IOException {
        try (Workbook mappe = new XSSFWorkbook(); ByteArrayOutputStream ausgabe = new ByteArrayOutputStream()) {
            Sheet blatt = mappe.createSheet(statistik.art().getBezeichnung());

            Font fett = mappe.createFont();
            fett.setBold(true);
            CellStyle ueberschrift = mappe.createCellStyle();
            ueberschrift.setFont(fett);
            CellStyle euro = zahlenformat(mappe, "#,##0.00 \"€\"");
            // Prozentwerte liegen schon als 42,5 vor, deshalb nur ein angehängtes Zeichen.
            CellStyle prozent = zahlenformat(mappe, "0.0 \"%\"");
            CellStyle anzahl = zahlenformat(mappe, "0");

            int nr = 0;
            Cell titel = blatt.createRow(nr++).createCell(0);
            titel.setCellValue(statistik.art().getBezeichnung());
            titel.setCellStyle(ueberschrift);
            for (String zeile : kopf(statistik, erstellt)) {
                blatt.createRow(nr++).createCell(0).setCellValue(zeile);
            }
            nr++;

            Row spaltenzeile = blatt.createRow(nr++);
            spaltenzeile.createCell(0).setCellValue("Zeitraum");
            spaltenzeile.getCell(0).setCellStyle(ueberschrift);
            for (int i = 0; i < statistik.spalten().size(); i++) {
                Cell zelle = spaltenzeile.createCell(i + 1);
                zelle.setCellValue(statistik.spalten().get(i).titel());
                zelle.setCellStyle(ueberschrift);
            }

            for (Statistik.Zeile zeile : alleZeilen(statistik)) {
                Row reihe = blatt.createRow(nr++);
                reihe.createCell(0).setCellValue(zeile.zeitraum());
                for (int i = 0; i < zeile.werte().size(); i++) {
                    Cell zelle = reihe.createCell(i + 1);
                    zelle.setCellValue(zeile.werte().get(i).doubleValue());
                    zelle.setCellStyle(switch (statistik.spalten().get(i).einheit()) {
                        case EURO -> euro;
                        case PROZENT -> prozent;
                        case ANZAHL -> anzahl;
                    });
                }
            }

            // Feste Spaltenbreiten (Einheit: 1/256 Zeichen).
            for (int i = 0; i <= statistik.spalten().size(); i++) {
                blatt.setColumnWidth(i, 20 * 256);
            }
            mappe.write(ausgabe);
            return ausgabe.toByteArray();
        }
    }

    private CellStyle zahlenformat(Workbook mappe, String muster) {
        CellStyle stil = mappe.createCellStyle();
        stil.setDataFormat(mappe.createDataFormat().getFormat(muster));
        return stil;
    }

    // PDF im A4-Format: Kopf, Diagramm, darunter die Tabelle.
    private byte[] pdf(Statistik statistik, LocalDateTime erstellt) throws IOException {
        PDFont normal = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
        PDFont fett = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
        float breite = PDRectangle.A4.getWidth() - 2 * RAND;

        List<String> titel = new ArrayList<>();
        titel.add("Zeitraum");
        statistik.spalten().forEach(spalte -> titel.add(spalte.titel()));

        try (PDDocument dokument = new PDDocument(); ByteArrayOutputStream ausgabe = new ByteArrayOutputStream()) {
            PDPageContentStream stift = neueSeite(dokument);
            try {
                float y = PDRectangle.A4.getHeight() - RAND - 16;
                schreibe(stift, fett, 16, RAND, y, "Hotel Sparrenhof: " + statistik.art().getBezeichnung());
                y -= 22;
                for (String zeile : kopf(statistik, erstellt)) {
                    schreibe(stift, normal, 10, RAND, y, zeile);
                    y -= 14;
                }

                float bildhoehe = breite * StatistikDiagramm.HOEHE / StatistikDiagramm.BREITE;
                PDImageXObject bild = PDImageXObject.createFromByteArray(dokument, diagramm.alsPng(statistik),
                        "diagramm");
                y -= bildhoehe;
                stift.drawImage(bild, RAND, y, breite, bildhoehe);
                y -= 24;

                tabellenzeile(stift, fett, y, titel);
                y -= ZEILENHOEHE;

                List<Statistik.Zeile> zeilen = alleZeilen(statistik);
                for (int i = 0; i < zeilen.size(); i++) {
                    // Seite voll: neue Seite beginnen und die Spaltentitel wiederholen.
                    if (y < RAND) {
                        stift.close();
                        stift = neueSeite(dokument);
                        y = PDRectangle.A4.getHeight() - RAND - 10;
                        tabellenzeile(stift, fett, y, titel);
                        y -= ZEILENHOEHE;
                    }
                    Statistik.Zeile zeile = zeilen.get(i);
                    List<String> zellen = new ArrayList<>();
                    zellen.add(zeile.zeitraum());
                    for (int s = 0; s < zeile.werte().size(); s++) {
                        zellen.add(Statistik.formatiere(zeile.werte().get(s), statistik.spalten().get(s).einheit()));
                    }
                    // Die letzte Zeile ist die Gesamtzeile und wird fett.
                    tabellenzeile(stift, i == zeilen.size() - 1 ? fett : normal, y, zellen);
                    y -= ZEILENHOEHE;
                }
            } finally {
                stift.close();
            }
            dokument.save(ausgabe);
            return ausgabe.toByteArray();
        }
    }

    private PDPageContentStream neueSeite(PDDocument dokument) throws IOException {
        PDPage seite = new PDPage(PDRectangle.A4);
        dokument.addPage(seite);
        return new PDPageContentStream(dokument, seite);
    }

    // Die erste Spalte (Zeitraum) ist fest breit, den Rest teilen sich die Werte.
    private void tabellenzeile(PDPageContentStream stift, PDFont schrift, float y, List<String> zellen)
            throws IOException {
        float breite = PDRectangle.A4.getWidth() - 2 * RAND;
        float spaltenbreite = (breite - ERSTE_SPALTE) / (zellen.size() - 1);
        for (int i = 0; i < zellen.size(); i++) {
            float x = i == 0 ? RAND : RAND + ERSTE_SPALTE + (i - 1) * spaltenbreite;
            schreibe(stift, schrift, 9, x, y, zellen.get(i));
        }
    }

    private void schreibe(PDPageContentStream stift, PDFont schrift, float groesse, float x, float y,
                          String text) throws IOException {
        stift.beginText();
        stift.setFont(schrift, groesse);
        stift.newLineAtOffset(x, y);
        // Geschützte Leerzeichen aus den Zahlenformaten durch normale ersetzen.
        stift.showText(text.replace(' ', ' ').replace(' ', ' '));
        stift.endText();
    }
}
