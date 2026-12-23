// Lukas
package com.hsbi.hotelverwaltung.statistik;

import org.jfree.chart.ChartFactory;
import org.jfree.chart.JFreeChart;
import org.jfree.chart.StandardChartTheme;
import org.jfree.chart.axis.CategoryLabelPositions;
import org.jfree.chart.plot.CategoryPlot;
import org.jfree.chart.plot.PlotOrientation;
import org.jfree.chart.renderer.category.BarRenderer;
import org.jfree.chart.renderer.category.StandardBarPainter;
import org.jfree.data.category.DefaultCategoryDataset;
import org.springframework.stereotype.Component;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;

// Autor: DogaHSBI (Lukas Pohlmann)
// Zeichnet das Balkendiagramm einer Auswertung mit der Bibliothek JFreeChart für die PDF-Datei (UC32).
// Das Diagramm auf der Seite (UC31) zeichnet StatistikDiagrammAnsicht mit Chart.js.
@Component
public class StatistikDiagramm {

    // Breite und Höhe des Bildes in Pixeln.
    public static final int BREITE = 1000;
    public static final int HOEHE = 450;

    // Gibt das Diagramm als PNG-Bild zurück.
    public byte[] alsPng(Statistik statistik) {
        BufferedImage bild = zeichne(statistik).createBufferedImage(BREITE, HOEHE);
        try (ByteArrayOutputStream ausgabe = new ByteArrayOutputStream()) {
            ImageIO.write(bild, "png", ausgabe);
            return ausgabe.toByteArray();
        } catch (IOException fehler) {
            throw new UncheckedIOException(fehler);
        }
    }

    private JFreeChart zeichne(Statistik statistik) {
        DefaultCategoryDataset daten = new DefaultCategoryDataset();
        String reihe = statistik.diagrammSpalte().titel();
        for (Statistik.Zeile zeile : statistik.zeilen()) {
            daten.addValue(statistik.diagrammWert(zeile), reihe, zeile.zeitraum());
        }

        String einheit = switch (statistik.diagrammSpalte().einheit()) {
            case EURO -> "Euro";
            case PROZENT -> "Prozent";
            case ANZAHL -> "Anzahl";
        };
        JFreeChart diagramm = ChartFactory.createBarChart(
                statistik.art().getBezeichnung() + " " + statistik.zeitraumText(),
                null, einheit, daten, PlotOrientation.VERTICAL, false, false, false);
        StandardChartTheme.createLegacyTheme().apply(diagramm);
        diagramm.setBackgroundPaint(Color.WHITE);

        CategoryPlot plot = diagramm.getCategoryPlot();
        plot.setBackgroundPaint(Color.WHITE);
        plot.setRangeGridlinePaint(Color.LIGHT_GRAY);
        // Datumsangaben schräg, sonst überschneiden sie sich.
        plot.getDomainAxis().setCategoryLabelPositions(CategoryLabelPositions.UP_45);

        BarRenderer balken = (BarRenderer) plot.getRenderer();
        balken.setSeriesPaint(0, new Color(0x2F6690));
        balken.setBarPainter(new StandardBarPainter());
        balken.setShadowVisible(false);
        return diagramm;
    }
}
