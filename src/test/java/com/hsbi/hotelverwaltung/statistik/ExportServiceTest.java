// Lukas
package com.hsbi.hotelverwaltung.statistik;

import com.hsbi.hotelverwaltung.domain.Zimmerklasse;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Unit-Tests für den Export (UC32). Die erzeugten Dateien werden wieder eingelesen.
 *
 * @author DogaHSBI (Lukas Pohlmann)
 */
class ExportServiceTest {

    private static final LocalDateTime ERSTELLT = LocalDateTime.of(2026, 12, 8, 14, 30);

    private final ExportService service = new ExportService(new StatistikDiagramm());

    // Eine Umsatz-Auswertung mit der gewünschten Anzahl Zeilen.
    private Statistik umsatz(int tage) {
        List<Statistik.Zeile> zeilen = new ArrayList<>();
        for (int i = 1; i <= tage; i++) {
            zeilen.add(new Statistik.Zeile("Tag " + i, List.of(BigDecimal.ONE, new BigDecimal("1234.50"))));
        }
        return new Statistik(Statistikart.UMSATZ, LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30),
                Zimmerklasse.STANDARD,
                List.of(new Statistik.Spalte("Belegte Nächte", Statistik.Einheit.ANZAHL),
                        new Statistik.Spalte("Umsatz", Statistik.Einheit.EURO)),
                zeilen, new Statistik.Zeile("Gesamt", List.of(BigDecimal.TEN, new BigDecimal("9999.99"))),
                true, List.of());
    }

    @Test
    void csvEnthaeltKopfUndWerte() {
        String csv = new String(service.exportiere(umsatz(2), Exportformat.CSV, ERSTELLT), StandardCharsets.UTF_8);

        assertTrue(csv.contains("Zeitraum: 01.11.2026 bis 30.11.2026"));
        assertTrue(csv.contains("Zimmerklasse: Standard"));
        assertTrue(csv.contains("Erstellt am: 08.12.2026 14:30"));
        assertTrue(csv.contains("Zeitraum;Belegte Nächte;Umsatz (EUR)"));
        assertTrue(csv.contains("Tag 1;1;1234,50"));
        assertTrue(csv.contains("Gesamt;10;9999,99"));
    }

    @Test
    void excelEnthaeltZahlenStattText() throws IOException {
        byte[] datei = service.exportiere(umsatz(1), Exportformat.EXCEL, ERSTELLT);

        try (Workbook mappe = new XSSFWorkbook(new ByteArrayInputStream(datei))) {
            var blatt = mappe.getSheetAt(0);
            assertEquals("Umsatz", blatt.getRow(0).getCell(0).getStringCellValue());
            // Zeile 6 (Index 6) ist die erste Datenzeile: Titel, 3 Kopfzeilen, Leerzeile, Spaltentitel.
            assertEquals(1234.50, blatt.getRow(6).getCell(2).getNumericCellValue(), 0.001);
        }
    }

    @Test
    void pdfEnthaeltKopfDiagrammUndAlleZeilen() throws IOException {
        // 60 Zeilen passen nicht auf eine Seite.
        byte[] datei = service.exportiere(umsatz(60), Exportformat.PDF, ERSTELLT);

        try (PDDocument pdf = Loader.loadPDF(datei)) {
            String text = new PDFTextStripper().getText(pdf);
            assertTrue(pdf.getNumberOfPages() > 1);
            assertTrue(text.contains("Erstellt am: 08.12.2026 14:30"));
            assertTrue(text.contains("Zimmerklasse: Standard"));
            assertTrue(text.contains("Tag 60"));
            assertTrue(text.contains("9.999,99 €"));
            assertTrue(pdf.getPage(0).getResources().getXObjectNames().iterator().hasNext(), "Diagramm fehlt");
        }
    }

    @Test
    void dateinameNenntArtUndZeitraum() {
        assertEquals("umsatz_2026-11-01_2026-11-30.xlsx", service.dateiname(umsatz(1), Exportformat.EXCEL));
    }

    @Test
    void fehlerBeimErzeugenWirdGemeldet() {
        StatistikDiagramm kaputt = mock(StatistikDiagramm.class);
        when(kaputt.alsPng(any())).thenThrow(new IllegalStateException("Zeichnen fehlgeschlagen"));

        assertThrows(ExportException.class,
                () -> new ExportService(kaputt).exportiere(umsatz(1), Exportformat.PDF, ERSTELLT));
    }
}
