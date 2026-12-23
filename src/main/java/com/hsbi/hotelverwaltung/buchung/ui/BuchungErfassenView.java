// Fynn und Lukas
package com.hsbi.hotelverwaltung.buchung.ui;

import com.hsbi.hotelverwaltung.buchung.BucheZimmerAlsMitarbeiter;
import com.hsbi.hotelverwaltung.buchung.BuchungMitPreisen;
import com.hsbi.hotelverwaltung.domain.Belegungsart;
import com.hsbi.hotelverwaltung.domain.Buchung;
import com.hsbi.hotelverwaltung.domain.Gast;
import com.hsbi.hotelverwaltung.domain.Zimmer;
import com.hsbi.hotelverwaltung.domain.Zimmerklasse;
import com.hsbi.hotelverwaltung.gast.ui.GastAnlegenView;
import com.hsbi.hotelverwaltung.layout.MitarbeiterLayout;
import com.vaadin.flow.component.Key;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.datepicker.DatePicker;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.grid.GridVariant;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import jakarta.annotation.security.RolesAllowed;

import java.time.LocalDate;
import java.util.List;

// Seite "Neue Buchung". Gehört zu UC08 BucheZimmerAlsMitarbeiter.
// Die Seite prüft selbst keine Regeln, sondern fragt BucheZimmerAlsMitarbeiter.
//
// Aufbau der Seite von oben nach unten (jeder Bereich erscheint erst, wenn der vorige erledigt ist):
//   1. Gast suchen und auswählen          (Schritt 2 bis 4, E1: Gast fehlt → Gast anlegen)
//   2. Zeitraum und Zimmerwunsch, freie Zimmer (Schritt 5 bis 7, E2: nichts frei)
//   3. Zusammenfassung mit Preis           (Schritt 8 und 9, UC05 E1: Preis pro Nacht)
//   4. Bestätigen → Meldung mit Buchungsdaten (Schritt 10)
//
// Kommt man von "Verfügbarkeit prüfen", stehen Zimmer und Zeitraum schon in der Adresse
// (Zimmervormerkung). Nach der Gastwahl geht es dann direkt zur Zusammenfassung.
//
// @Route: Die Seite ist unter /buchungen/neu erreichbar, im Rahmen des Mitarbeiterportals.
// @RolesAllowed: Nur Mitarbeiter und Hotelleitung dürfen Buchungen erfassen.
@Route(value = "buchungen/neu", layout = MitarbeiterLayout.class)
@PageTitle("Neue Buchung | Hotel Sparrenhof")
@RolesAllowed({"MITARBEITER", "HOTELLEITUNG"})
public class BuchungErfassenView extends VerticalLayout implements BeforeEnterObserver {

    private final BucheZimmerAlsMitarbeiter service;

    // Hinweis ganz oben, solange ein Zimmer aus der Verfügbarkeitsprüfung vorgemerkt ist
    private final Paragraph vormerkungHinweis = new Paragraph();

    // ---------- 1. Gast ----------
    private final TextField gastSuchfeld = new TextField("Gast suchen");
    private final Grid<Gast> gastTreffer = new Grid<>();
    private final VerticalLayout keinGastBereich = new VerticalLayout();

    // ---------- 2. Zeitraum und Zimmerwunsch ----------
    private final VerticalLayout wunschBereich = new VerticalLayout();
    private final H3 gastUeberschrift = new H3();
    private final DatePicker anreise = new DatePicker("Anreise");
    private final DatePicker abreise = new DatePicker("Abreise");
    private final ComboBox<Belegungsart> belegungsart = new ComboBox<>("Belegungsart");
    private final ComboBox<Zimmerklasse> zimmerklasse = new ComboBox<>("Zimmerklasse");
    private final Paragraph zimmerHinweis = new Paragraph();
    private final Grid<Zimmer> freieZimmer = new Grid<>();

    // ---------- 3. Zusammenfassung ----------
    private final VerticalLayout zusammenfassung = new VerticalLayout();
    private final VerticalLayout zusammenfassungInhalt = new VerticalLayout();

    // Stand der Eingabe
    private Gast gewaehlterGast;
    private LocalDate gesuchteAnreise;   // Zeitraum der letzten Zimmersuche. Damit wird gebucht,
    private LocalDate gesuchteAbreise;   // auch wenn danach jemand das Datum ändert.
    private BuchungMitPreisen vorschau;  // noch nicht gespeichert
    private Zimmervormerkung vormerkung; // null = nichts vorgemerkt

    // Konstruktor: baut die Seite auf. Spring übergibt den Service automatisch.
    public BuchungErfassenView(BucheZimmerAlsMitarbeiter service) {
        this.service = service;
        vormerkungHinweis.setVisible(false);
        add(new H2("Neue Buchung"), vormerkungHinweis, erstelleGastBereich(), erstelleWunschBereich(),
                erstelleZusammenfassung());
    }

    // Vaadin ruft das vor dem Anzeigen der Seite auf: Vormerkung aus der Adresse lesen.
    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        Zimmervormerkung neu = Zimmervormerkung.aus(event.getLocation().getQueryParameters()).orElse(null);
        if (neu == null) {
            vormerkungVerwerfen();
            return;
        }
        zuruecksetzen();
        vormerkung = neu;
        anreise.setValue(neu.anreise());
        abreise.setValue(neu.abreise());
        vormerkungHinweis.setText("Vorgemerkt: Zimmer " + neu.zimmerNr() + " für "
                + Anzeige.zeitraum(neu.anreise(), neu.abreise()) + ". Bitte zuerst den Gast auswählen.");
        vormerkungHinweis.setVisible(true);
    }

    // ---------- Aufbau der Seite ----------

    private VerticalLayout erstelleGastBereich() {
        gastSuchfeld.setPlaceholder("Name, E-Mail-Adresse oder Gastnummer");
        gastSuchfeld.setWidth("24rem");
        Button suchen = new Button("Suchen", klick -> gastSuchen());
        suchen.addThemeVariants(ButtonVariant.PRIMARY);
        suchen.addClickShortcut(Key.ENTER);
        HorizontalLayout leiste = new HorizontalLayout(gastSuchfeld, suchen);
        leiste.setAlignItems(FlexComponent.Alignment.BASELINE);

        gastTreffer.addColumn(Gast::getGastNr).setHeader("Gastnr.").setAutoWidth(true).setFlexGrow(0);
        gastTreffer.addColumn(Gast::getVollerName).setHeader("Name").setAutoWidth(true);
        gastTreffer.addColumn(gast -> Anzeige.datum(gast.getGeburtsdatum())).setHeader("Geburtsdatum").setAutoWidth(true);
        gastTreffer.addColumn(Gast::getEmail).setHeader("E-Mail").setFlexGrow(1);
        gastTreffer.addThemeVariants(GridVariant.ROW_STRIPES);
        gastTreffer.setAllRowsVisible(true);
        gastTreffer.addItemClickListener(klick -> gastAuswaehlen(klick.getItem()));
        gastTreffer.setVisible(false);

        // E1: Gast nicht gefunden → Gästeprofil anlegen (UC11)
        Button anlegen = new Button("Gästeprofil anlegen", klick -> UI.getCurrent().navigate(GastAnlegenView.class));
        keinGastBereich.add(new Paragraph("Kein passender Gast gefunden. Bitte zuerst ein Gästeprofil anlegen "
                + "und danach hier erneut suchen."), anlegen);
        keinGastBereich.setPadding(false);
        keinGastBereich.setVisible(false);

        VerticalLayout bereich = new VerticalLayout(leiste, gastTreffer, keinGastBereich);
        bereich.setPadding(false);
        return bereich;
    }

    private VerticalLayout erstelleWunschBereich() {
        belegungsart.setItems(Belegungsart.values());
        belegungsart.setItemLabelGenerator(Belegungsart::getBezeichnung);
        belegungsart.setClearButtonVisible(true);
        zimmerklasse.setItems(Zimmerklasse.values());
        zimmerklasse.setItemLabelGenerator(Zimmerklasse::getBezeichnung);
        zimmerklasse.setClearButtonVisible(true);
        anreise.setValue(LocalDate.now());
        abreise.setValue(LocalDate.now().plusDays(1));

        // Sucht oder wählt der Mitarbeiter selbst, gilt die Vormerkung nicht mehr.
        Button suchen = new Button("Freie Zimmer suchen", klick -> {
            vormerkungVerwerfen();
            zimmerSuchen();
        });
        suchen.addThemeVariants(ButtonVariant.PRIMARY);
        HorizontalLayout formular = new HorizontalLayout(anreise, abreise, belegungsart, zimmerklasse, suchen);
        formular.setAlignItems(FlexComponent.Alignment.BASELINE);

        freieZimmer.addColumn(Zimmer::getZimmerNr).setHeader("Zimmer").setAutoWidth(true).setFlexGrow(0);
        freieZimmer.addColumn(Zimmer::getEtage).setHeader("Etage").setAutoWidth(true).setFlexGrow(0);
        freieZimmer.addColumn(zimmer -> zimmer.getBelegungsart().getBezeichnung()).setHeader("Belegungsart").setAutoWidth(true);
        freieZimmer.addColumn(zimmer -> zimmer.getZimmerklasse().getBezeichnung()).setHeader("Zimmerklasse").setFlexGrow(1);
        freieZimmer.addThemeVariants(GridVariant.ROW_STRIPES);
        freieZimmer.setAllRowsVisible(true);
        freieZimmer.addItemClickListener(klick -> {
            vormerkungVerwerfen();
            zimmerAuswaehlen(klick.getItem());
        });
        freieZimmer.setVisible(false);

        wunschBereich.add(gastUeberschrift, formular, zimmerHinweis, freieZimmer);
        wunschBereich.setPadding(false);
        wunschBereich.setVisible(false);
        return wunschBereich;
    }

    private VerticalLayout erstelleZusammenfassung() {
        Button bestaetigen = new Button("Buchung bestätigen", klick -> bestaetigen());
        bestaetigen.addThemeVariants(ButtonVariant.PRIMARY);
        Button abbrechen = new Button("Abbrechen", klick -> abbrechen());
        abbrechen.addThemeVariants(ButtonVariant.TERTIARY);

        zusammenfassungInhalt.setPadding(false);
        zusammenfassung.add(new H3("Zusammenfassung"), zusammenfassungInhalt, new HorizontalLayout(bestaetigen, abbrechen));
        zusammenfassung.addClassName("aura-surface");
        zusammenfassung.setVisible(false);
        return zusammenfassung;
    }

    // ---------- Ablauf ----------

    // Schritt 3: Gast suchen.
    private void gastSuchen() {
        try {
            List<Gast> treffer = service.findeGast(gastSuchfeld.getValue());
            gastTreffer.setItems(treffer);
            gastTreffer.setVisible(!treffer.isEmpty());
            keinGastBereich.setVisible(treffer.isEmpty());   // E1
        } catch (IllegalArgumentException fehler) {
            Anzeige.fehler(fehler.getMessage());
        }
    }

    // Schritt 3 und 4: Gast gewählt → Eingabemaske für Zeitraum und Wunsch zeigen.
    void gastAuswaehlen(Gast gast) {
        gewaehlterGast = gast;
        gastUeberschrift.setText("Buchung für " + gast.getVollerName() + " (Gastnr. " + gast.getGastNr() + ")");
        wunschBereich.setVisible(true);
        freieZimmer.setVisible(false);
        zimmerHinweis.setText("");
        zusammenfassung.setVisible(false);
        if (vormerkung != null) {
            vorgemerktesZimmerWaehlen();
        }
    }

    // Sucht im vorgemerkten Zeitraum neu, weil das Zimmer inzwischen gebucht sein kann.
    // Ist es noch frei, wird es ausgewählt. Gebucht wird erst mit "Buchung bestätigen".
    // Die Vormerkung bleibt bestehen, falls der Mitarbeiter noch den Gast wechselt.
    private void vorgemerktesZimmerWaehlen() {
        anreise.setValue(vormerkung.anreise());
        abreise.setValue(vormerkung.abreise());
        belegungsart.clear();
        zimmerklasse.clear();
        zimmerSuchen().stream()
                .filter(zimmer -> zimmer.getZimmerNr() == vormerkung.zimmerNr())
                .findFirst()
                .ifPresentOrElse(zimmer -> {
                    freieZimmer.select(zimmer);
                    zimmerAuswaehlen(zimmer);
                }, () -> {
                    Anzeige.fehler("Zimmer " + vormerkung.zimmerNr()
                            + " ist nicht mehr frei. Bitte ein anderes Zimmer wählen.");
                    vormerkungVerwerfen();
                });
    }

    private void vormerkungVerwerfen() {
        vormerkung = null;
        vormerkungHinweis.setVisible(false);
    }

    // Schritt 5 und 6: Freie Zimmer suchen (UC04).
    // Gibt die gefundenen Zimmer zurück (leer, wenn nichts frei oder die Eingabe ungültig ist).
    private List<Zimmer> zimmerSuchen() {
        zusammenfassung.setVisible(false);
        try {
            List<Zimmer> zimmer = service.findeFreieZimmer(anreise.getValue(), abreise.getValue(),
                    belegungsart.getValue(), zimmerklasse.getValue());
            gesuchteAnreise = anreise.getValue();
            gesuchteAbreise = abreise.getValue();

            if (zimmer.isEmpty()) {
                // E2: Kein passendes Zimmer frei
                freieZimmer.setVisible(false);
                zimmerHinweis.setText("Im Zeitraum ist kein passendes Zimmer frei. "
                        + "Bitte Zeitraum, Belegungsart oder Klasse ändern oder abbrechen.");
            } else {
                freieZimmer.setItems(zimmer);
                freieZimmer.setVisible(true);
                zimmerHinweis.setText(zimmer.size() + " freie(s) Zimmer für "
                        + Anzeige.zeitraum(gesuchteAnreise, gesuchteAbreise) + ". Bitte ein Zimmer auswählen.");
            }
            return zimmer;
        } catch (IllegalArgumentException fehler) {
            // z. B. Abreise vor Anreise
            freieZimmer.setVisible(false);
            zimmerHinweis.setText("");
            Anzeige.fehler(fehler.getMessage());
            return List.of();
        }
    }

    // Schritt 7 und 8: Zimmer gewählt → Preis berechnen (UC05) und Zusammenfassung zeigen.
    private void zimmerAuswaehlen(Zimmer zimmer) {
        try {
            vorschau = service.erstelleBuchungsvorschau(gewaehlterGast, zimmer, gesuchteAnreise, gesuchteAbreise);
        } catch (IllegalArgumentException fehler) {
            // UC05 E2: kein Preis hinterlegt → keine Buchung möglich
            vorschau = null;
            zusammenfassung.setVisible(false);
            Anzeige.fehler(fehler.getMessage());
            return;
        }

        zusammenfassungInhalt.removeAll();
        zusammenfassungInhalt.add(
                new Paragraph("Gast: " + gewaehlterGast.getVollerName()),
                new Paragraph(Anzeige.zimmer(zimmer)),
                new Paragraph("Zeitraum: " + Anzeige.zeitraum(gesuchteAnreise, gesuchteAbreise)),
                new PreisaufstellungAnzeige(vorschau.preise()));
        zusammenfassung.setVisible(true);
    }

    // Schritt 9 und 10: Buchung speichern und Meldung mit den Buchungsdaten zeigen.
    private void bestaetigen() {
        try {
            Buchung buchung = service.buchungSpeichern(vorschau);
            Anzeige.erfolg("Buchung Nr. " + buchung.getBuchungsNr() + " gespeichert: "
                    + Anzeige.zimmer(buchung.getZimmer()) + ", "
                    + Anzeige.zeitraum(buchung.getAnreise(), buchung.getAbreise())
                    + ", Gesamtpreis " + Anzeige.preis(buchung.getGesamtpreis()) + ".");
            zuruecksetzen();
        } catch (IllegalStateException fehler) {
            // Das Zimmer wurde inzwischen von jemand anderem gebucht: Liste neu laden.
            Anzeige.fehler(fehler.getMessage());
            zimmerSuchen();
        } catch (IllegalArgumentException fehler) {
            Anzeige.fehler(fehler.getMessage());
        }
    }

    // Abbruch: Alle Eingaben werden verworfen, in der Datenbank bleibt nichts zurück (E2).
    private void abbrechen() {
        zuruecksetzen();
        Anzeige.hinweis("Buchung abgebrochen. Es wurde nichts gespeichert.");
    }

    // Seite in den Anfangszustand bringen.
    private void zuruecksetzen() {
        gewaehlterGast = null;
        vorschau = null;
        vormerkungVerwerfen();
        gastSuchfeld.clear();
        gastTreffer.setVisible(false);
        keinGastBereich.setVisible(false);
        wunschBereich.setVisible(false);
        freieZimmer.setVisible(false);
        zimmerHinweis.setText("");
        zusammenfassung.setVisible(false);
    }
}