package com.hsbi.hotelverwaltung.statistik;

import com.hsbi.hotelverwaltung.domain.Zimmerklasse;
import com.hsbi.hotelverwaltung.layout.MitarbeiterLayout;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.card.Card;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.datepicker.DatePicker;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Image;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.orderedlayout.FlexLayout;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.server.streams.DownloadHandler;
import com.vaadin.flow.server.streams.DownloadResponse;
import jakarta.annotation.security.RolesAllowed;

import java.io.ByteArrayInputStream;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;

// Seite "Statistik & Export" der Hotelleitung. Gehört zu UC31 ZeigeStatistik.
// Oben: Art, Zeitraum und optional die Zimmerklasse. Darunter Kennzahlen, Diagramm und Tabelle.
// Der Button "Exportieren" führt zu UC32 (ExportDialog).
@Route(value = "verwaltung/statistik", layout = MitarbeiterLayout.class)
@PageTitle("Statistik | Hotel Sparrenhof")
@RolesAllowed("HOTELLEITUNG")
public class StatistikView extends VerticalLayout {

    private final StatistikService statistikService;
    private final StatistikDiagramm diagramm;

    private final ComboBox<Statistikart> art = new ComboBox<>("Art");
    private final DatePicker von = new DatePicker("Von (erste Nacht)");
    private final DatePicker bis = new DatePicker("Bis (letzte Nacht)");
    private final ComboBox<Zimmerklasse> zimmerklasse = new ComboBox<>("Zimmerklasse");
    private final Button exportieren = new Button("Exportieren");

    private final Paragraph meldung = new Paragraph();
    private final VerticalLayout ergebnis = new VerticalLayout();

    // Die angezeigte Auswertung. Genau diese wird exportiert, auch wenn die Felder danach geändert werden.
    private Statistik angezeigt;

    public StatistikView(StatistikService statistikService, StatistikDiagramm diagramm,
                         ExportService exportService) {
        this.statistikService = statistikService;
        this.diagramm = diagramm;

        art.setItems(Statistikart.values());
        art.setItemLabelGenerator(Statistikart::getBezeichnung);
        art.setValue(Statistikart.AUSLASTUNG);

        // Vorbelegung: die letzten 30 Nächte.
        von.setLocale(Locale.GERMANY);
        bis.setLocale(Locale.GERMANY);
        von.setValue(LocalDate.now().minusDays(30));
        bis.setValue(LocalDate.now().minusDays(1));

        zimmerklasse.setItems(Zimmerklasse.values());
        zimmerklasse.setItemLabelGenerator(Zimmerklasse::getBezeichnung);
        zimmerklasse.setPlaceholder("alle");
        zimmerklasse.setClearButtonVisible(true);

        Button anzeigen = new Button("Anzeigen", klick -> anzeigen());
        anzeigen.addThemeVariants(ButtonVariant.PRIMARY);

        // Exportieren geht erst, wenn eine Auswertung angezeigt ist (UC32, Vorbedingung).
        exportieren.setEnabled(false);
        exportieren.addClickListener(klick -> new ExportDialog(exportService, angezeigt).open());

        FlexLayout eingabe = new FlexLayout(art, von, bis, zimmerklasse, anzeigen, exportieren);
        eingabe.setFlexWrap(FlexLayout.FlexWrap.WRAP);
        eingabe.getStyle().set("gap", "1rem").set("align-items", "end");

        ergebnis.setPadding(false);
        add(new H2("Statistik & Export"), eingabe, meldung, ergebnis);
    }

    // Klick auf "Anzeigen" (UC31, Schritte 3 bis 5).
    private void anzeigen() {
        angezeigt = null;
        exportieren.setEnabled(false);
        ergebnis.removeAll();
        meldung.setText("");
        try {
            Statistik statistik = statistikService.erstelle(art.getValue(), von.getValue(), bis.getValue(),
                    zimmerklasse.getValue());
            if (!statistik.hatDaten()) {
                // E1: keine Daten, anderen Zeitraum vorschlagen.
                meldung.setText("Im gewählten Zeitraum liegen keine Daten vor. "
                        + statistikService.vorschlagBeiLeeremZeitraum(art.getValue(), zimmerklasse.getValue()));
                return;
            }
            zeigeErgebnis(statistik);
            angezeigt = statistik;
            exportieren.setEnabled(true);
        } catch (IllegalArgumentException fehler) {
            meldung.setText(fehler.getMessage());
        }
    }

    // Kennzahlen, Diagramm, Tabelle und Hinweise der Auswertung.
    private void zeigeErgebnis(Statistik statistik) {
        ergebnis.removeAll();
        ergebnis.add(kennzahlen(statistik), bild(statistik), tabelle(statistik));
        statistik.hinweise().forEach(hinweis -> ergebnis.add(new Paragraph(hinweis)));
    }

    // Drei Karten: Gesamtwert, höchster und niedrigster Wert der Diagramm-Spalte.
    private Div kennzahlen(Statistik statistik) {
        Statistik.Spalte spalte = statistik.diagrammSpalte();

        // Alle Zeilen durchgehen und sich die mit dem größten und dem kleinsten Wert merken.
        Statistik.Zeile hoechste = statistik.zeilen().get(0);
        Statistik.Zeile niedrigste = statistik.zeilen().get(0);
        for (Statistik.Zeile zeile : statistik.zeilen()) {
            if (statistik.diagrammWert(zeile).compareTo(statistik.diagrammWert(hoechste)) > 0) {
                hoechste = zeile;
            }
            if (statistik.diagrammWert(zeile).compareTo(statistik.diagrammWert(niedrigste)) < 0) {
                niedrigste = zeile;
            }
        }

        Div reihe = new Div(
                karte("Gesamt", Statistik.formatiere(statistik.diagrammWert(statistik.gesamt()), spalte.einheit()),
                        spalte.titel() + ", " + statistik.zeitraumText()),
                karte("Höchster Wert", Statistik.formatiere(statistik.diagrammWert(hoechste), spalte.einheit()),
                        hoechste.zeitraum()),
                karte("Niedrigster Wert", Statistik.formatiere(statistik.diagrammWert(niedrigste), spalte.einheit()),
                        niedrigste.zeitraum()));
        reihe.addClassName("kennzahlen");
        return reihe;
    }

    private Card karte(String beschriftung, String wert, String zusatz) {
        Card karte = new Card();
        karte.addClassName("kennzahl");
        karte.setTitle(new Span(wert));
        Span titel = new Span(beschriftung);
        titel.addClassName("eyebrow");
        Span unterzeile = new Span(zusatz);
        unterzeile.addClassName("nebentext");
        karte.add(titel, unterzeile);
        return karte;
    }

    // Das Diagramm als PNG-Bild (JFreeChart), dasselbe Diagramm wie im PDF (UC32).
    private Image bild(Statistik statistik) {
        byte[] png = diagramm.alsPng(statistik);
        DownloadHandler quelle = DownloadHandler.fromInputStream(anfrage -> new DownloadResponse(
                new ByteArrayInputStream(png), "diagramm.png", "image/png", png.length)).inline();
        Image bild = new Image(quelle, "Diagramm " + statistik.art().getBezeichnung()
                + ", die Werte stehen in der Tabelle darunter");
        bild.setWidth("100%");
        bild.setMaxWidth(StatistikDiagramm.BREITE + "px");
        return bild;
    }

    // Die Tabelle zum Diagramm. Die Gesamtwerte stehen in der Fußzeile.
    private Grid<Statistik.Zeile> tabelle(Statistik statistik) {
        Grid<Statistik.Zeile> tabelle = new Grid<>();
        tabelle.addColumn(Statistik.Zeile::zeitraum).setHeader("Zeitraum").setFooter("Gesamt");
        List<Statistik.Spalte> spalten = statistik.spalten();
        for (int i = 0; i < spalten.size(); i++) {
            int nr = i;
            Statistik.Einheit einheit = spalten.get(i).einheit();
            tabelle.addColumn(zeile -> Statistik.formatiere(zeile.werte().get(nr), einheit))
                    .setHeader(spalten.get(i).titel())
                    .setFooter(Statistik.formatiere(statistik.gesamt().werte().get(i), einheit));
        }
        tabelle.setItems(statistik.zeilen());
        tabelle.setAllRowsVisible(true);
        return tabelle;
    }
}
