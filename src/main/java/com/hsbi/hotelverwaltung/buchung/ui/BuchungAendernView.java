// Fynn
package com.hsbi.hotelverwaltung.buchung.ui;

import com.hsbi.hotelverwaltung.buchung.AendereBuchung;
import com.hsbi.hotelverwaltung.buchung.BuchungMitPreisen;
import com.hsbi.hotelverwaltung.buchung.Preisaufstellung;
import com.hsbi.hotelverwaltung.domain.Belegungsart;
import com.hsbi.hotelverwaltung.domain.Buchung;
import com.hsbi.hotelverwaltung.domain.Zimmer;
import com.hsbi.hotelverwaltung.domain.Zimmerklasse;
import com.hsbi.hotelverwaltung.layout.MitarbeiterLayout;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.datepicker.DatePicker;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.grid.GridVariant;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import jakarta.annotation.security.RolesAllowed;

import java.time.LocalDate;
import java.util.List;
import java.util.function.Consumer;

// Seite "Buchung ändern". Gehört zu UC09 ÄndereBuchung.
// Die Seite prüft selbst keine Regeln, sondern fragt AendereBuchung.
//
// Aufbau der Seite von oben nach unten:
//   1. Buchung suchen und auswählen        (Schritt 2 bis 4)
//   2. Eingabemaske mit neuem Zeitraum, Belegungsart und Klasse (Schritt 5)
//   3. Zimmerliste, erscheint bei Bedarf (Schritt 6 und 7):
//      - "Freie Zimmer anzeigen" oder geänderte Kategorie → freie Zimmer der gewählten Kategorie
//      - E1: Das Zimmer ist im neuen Zeitraum belegt → freie Zimmer der gewählten Kategorie
//      - E2: "Zimmerwechsel wegen Defekt" → freie Ersatzzimmer für den restlichen Aufenthalt
//   4. Zusammenfassung mit altem und neuem Preis, erst dann wird gespeichert (Schritt 8 bis 10)
//
// @Route: Die Seite ist unter /buchungen/aendern erreichbar, im Rahmen des Mitarbeiterportals.
// @RolesAllowed: Nur Mitarbeiter und Hotelleitung dürfen Buchungen ändern.
@Route(value = "buchungen/aendern", layout = MitarbeiterLayout.class)
@PageTitle("Buchung ändern | Hotel Sparrenhof")
@RolesAllowed({"MITARBEITER", "HOTELLEITUNG"})
public class BuchungAendernView extends VerticalLayout {

    private final AendereBuchung service;
    private final BuchungAuswahl auswahl;

    // ---------- 2. Eingabemaske ----------
    private final VerticalLayout bearbeitung = new VerticalLayout();
    private final H3 ueberschrift = new H3();
    private final VerticalLayout aktuelleDaten = new VerticalLayout();
    private final Paragraph statusHinweis = new Paragraph();
    private final DatePicker anreise = new DatePicker("Neue Anreise");
    private final DatePicker abreise = new DatePicker("Neue Abreise");
    private final ComboBox<Belegungsart> belegungsart = new ComboBox<>("Belegungsart");
    private final ComboBox<Zimmerklasse> zimmerklasse = new ComboBox<>("Zimmerklasse");
    private final Button speichern = new Button("Änderung speichern", klick -> aenderungPruefen());
    private final Button anderesZimmer = new Button("Freie Zimmer anzeigen", klick -> freieZimmerZeigen(
            "Freie Zimmer im neuen Zeitraum. Ein Klick wählt das Zimmer und zeigt den neuen Preis."));
    private final Button defekt = new Button("Zimmerwechsel wegen Defekt", klick -> ersatzzimmerZeigen());

    // ---------- 3. Zimmerliste ----------
    private final VerticalLayout zimmerBereich = new VerticalLayout();
    private final Paragraph zimmerHinweis = new Paragraph();
    private final Grid<Zimmer> zimmerListe = new Grid<>();
    // Was ein Klick in der Zimmerliste auslöst: Zimmer bestätigen (Schritt 7) oder Ersatzzimmer (E2).
    private Consumer<Zimmer> beiZimmerKlick = zimmer -> { };

    // Die Buchung, die gerade bearbeitet wird (null = keine gewählt).
    private Buchung buchung;

    // Konstruktor: baut die Seite auf. Spring übergibt den Service automatisch.
    public BuchungAendernView(AendereBuchung service) {
        this.service = service;
        this.auswahl = new BuchungAuswahl(service::sucheBuchung, this::buchungAuswaehlen);
        add(new H2("Buchung ändern"), auswahl, erstelleBearbeitung());
    }

    // ---------- Aufbau der Seite ----------

    private VerticalLayout erstelleBearbeitung() {
        aktuelleDaten.setPadding(false);
        aktuelleDaten.setSpacing(false);
        statusHinweis.addClassName("warntext");   // orange Schrift aus styles.css (Design „Schlosspark“)

        speichern.addThemeVariants(ButtonVariant.PRIMARY);
        Button abbrechen = new Button("Abbrechen", klick -> abbrechen());
        abbrechen.addThemeVariants(ButtonVariant.TERTIARY);

        belegungsart.setItems(Belegungsart.values());
        belegungsart.setItemLabelGenerator(Belegungsart::getBezeichnung);
        zimmerklasse.setItems(Zimmerklasse.values());
        zimmerklasse.setItemLabelGenerator(Zimmerklasse::getBezeichnung);

        HorizontalLayout zeitraum = new HorizontalLayout(anreise, abreise, belegungsart, zimmerklasse);
        zeitraum.setAlignItems(FlexComponent.Alignment.BASELINE);

        zimmerListe.addColumn(Zimmer::getZimmerNr).setHeader("Zimmer").setAutoWidth(true).setFlexGrow(0);
        zimmerListe.addColumn(Zimmer::getEtage).setHeader("Etage").setAutoWidth(true).setFlexGrow(0);
        zimmerListe.addColumn(zimmer -> zimmer.getBelegungsart().getBezeichnung()).setHeader("Belegungsart").setAutoWidth(true);
        zimmerListe.addColumn(zimmer -> zimmer.getZimmerklasse().getBezeichnung()).setHeader("Zimmerklasse").setFlexGrow(1);
        zimmerListe.addThemeVariants(GridVariant.ROW_STRIPES);
        zimmerListe.setAllRowsVisible(true);
        zimmerListe.addItemClickListener(klick -> beiZimmerKlick.accept(klick.getItem()));
        zimmerBereich.add(zimmerHinweis, zimmerListe);
        zimmerBereich.setPadding(false);
        zimmerBereich.setVisible(false);

        bearbeitung.add(ueberschrift, aktuelleDaten, statusHinweis, zeitraum,
                new HorizontalLayout(speichern, anderesZimmer, defekt, abbrechen), zimmerBereich);
        bearbeitung.setPadding(false);
        bearbeitung.setVisible(false);
        return bearbeitung;
    }

    // ---------- Ablauf ----------

    // Schritt 3 und 4: Buchung gewählt → Daten in der Eingabemaske zeigen.
    private void buchungAuswaehlen(Buchung gewaehlt) {
        try {
            // Neu laden, damit der aktuelle Stand angezeigt wird
            buchung = service.ladeBuchung(gewaehlt.getBuchungsNr());
        } catch (IllegalArgumentException fehler) {
            Anzeige.fehler(fehler.getMessage());
            return;
        }

        ueberschrift.setText("Buchung Nr. " + buchung.getBuchungsNr());
        aktuelleDaten.removeAll();
        aktuelleDaten.add(Anzeige.buchungsdetails(buchung));
        anreise.setValue(buchung.getAnreise());
        abreise.setValue(buchung.getAbreise());
        belegungsart.setValue(buchung.getZimmer().getBelegungsart());
        zimmerklasse.setValue(buchung.getZimmer().getZimmerklasse());

        // Zeitraum und Zimmer ändern geht nur bei "gebucht" (Vorbedingung 1).
        // Zimmerwechsel wegen Defekt geht nur, wenn das Zimmer gesperrt ist (E2).
        boolean aenderbar = service.darfGeaendertWerden(buchung);
        boolean defektWechsel = service.darfWegenDefektWechseln(buchung);
        anreise.setEnabled(aenderbar);
        abreise.setEnabled(aenderbar);
        belegungsart.setEnabled(aenderbar);
        zimmerklasse.setEnabled(aenderbar);
        speichern.setEnabled(aenderbar);
        anderesZimmer.setEnabled(aenderbar);
        defekt.setEnabled(defektWechsel);

        if (!aenderbar) {
            statusHinweis.setText("Der Gast ist bereits eingecheckt. Zeitraum und Zimmer können nicht mehr "
                    + "geändert werden, nur ein Zimmerwechsel wegen Defekt ist möglich.");
        } else if (defektWechsel) {
            statusHinweis.setText("Zimmer " + buchung.getZimmer().getZimmerNr() + " ist gesperrt ("
                    + buchung.getZimmer().getSperrgrund() + "). Bitte ein Ersatzzimmer wählen.");
        } else {
            statusHinweis.setText("");
        }
        statusHinweis.setVisible(!statusHinweis.getText().isEmpty());

        zimmerBereich.setVisible(false);
        bearbeitung.setVisible(true);
    }

    // Schritt 5: "Änderung speichern" geklickt.
    // Passt das bisherige Zimmer zur gewählten Kategorie, geht es mit diesem Zimmer weiter.
    // Hat der Mitarbeiter Belegungsart oder Klasse geändert, muss er ein neues Zimmer wählen.
    private void aenderungPruefen() {
        Zimmer bisheriges = buchung.getZimmer();
        if (belegungsart.getValue() == bisheriges.getBelegungsart()
                && zimmerklasse.getValue() == bisheriges.getZimmerklasse()) {
            bestaetigen(bisheriges);
        } else {
            freieZimmerZeigen("Die Zimmerkategorie hat sich geändert. Bitte ein freies Zimmer auswählen.");
        }
    }

    // Schritt 8 und 9: Zusammenfassung mit altem und neuem Gesamtpreis, der Mitarbeiter bestätigt.
    // Erweiterung "Abbruch nach der Zusammenfassung": Die Buchung bleibt unverändert.
    private void bestaetigen(Zimmer zimmer) {
        Preisaufstellung neuePreise;
        try {
            neuePreise = service.berechnePreis(zimmer, anreise.getValue(), abreise.getValue());
        } catch (IllegalArgumentException fehler) {
            // z. B. Abreise vor Anreise oder kein Preis hinterlegt (UC05 E2)
            Anzeige.fehler(fehler.getMessage());
            return;
        }

        Dialog dialog = new Dialog();
        dialog.setHeaderTitle("Änderung von Buchung Nr. " + buchung.getBuchungsNr() + " bestätigen");
        dialog.add(new Paragraph("Bisher: " + Anzeige.zimmer(buchung.getZimmer()) + ", "
                        + Anzeige.zeitraum(buchung.getAnreise(), buchung.getAbreise())
                        + ", " + Anzeige.preis(buchung.getGesamtpreis())),
                new Paragraph("Neu: " + Anzeige.zimmer(zimmer) + ", "
                        + Anzeige.zeitraum(anreise.getValue(), abreise.getValue())),
                new PreisaufstellungAnzeige(neuePreise));

        // Bleibt das Zimmer gleich, wird null übergeben (bisheriges Zimmer behalten).
        Zimmer neuesZimmer = zimmer.getZimmerNr() == buchung.getZimmer().getZimmerNr() ? null : zimmer;
        Button speichernKnopf = new Button("Änderung speichern", klick -> {
            dialog.close();
            speichern(neuesZimmer);
        });
        speichernKnopf.addThemeVariants(ButtonVariant.PRIMARY);
        Button abbrechen = new Button("Abbrechen", klick -> {
            dialog.close();
            Anzeige.hinweis("Änderung nicht gespeichert. Die Buchung bleibt unverändert.");
        });
        dialog.getFooter().add(abbrechen, speichernKnopf);
        dialog.open();
    }

    // Schritt 10: Änderung speichern.
    // Bekommt: das neue Zimmer, oder null, wenn das bisherige Zimmer bleiben soll.
    private void speichern(Zimmer neuesZimmer) {
        try {
            BuchungMitPreisen ergebnis = service.aendereBuchung(
                    buchung.getBuchungsNr(), neuesZimmer, anreise.getValue(), abreise.getValue());
            zeigeErgebnis(ergebnis);
            fertig();
        } catch (IllegalStateException fehler) {
            Anzeige.fehler(fehler.getMessage());
            // E1: Zimmer belegt → freie Zimmer der gewählten Kategorie anbieten.
            // Hat sich dagegen der Status geändert, die Buchung neu laden.
            Buchung aktuell = service.ladeBuchung(buchung.getBuchungsNr());
            if (service.darfGeaendertWerden(aktuell)) {
                freieZimmerZeigen("Das Zimmer ist im neuen Zeitraum belegt. Freie Zimmer der gewählten Kategorie: "
                        + "Ein Klick wählt das Zimmer und zeigt den neuen Preis.");
            } else {
                buchungAuswaehlen(aktuell);
            }
        } catch (IllegalArgumentException fehler) {
            // z. B. Abreise vor Anreise oder kein Preis hinterlegt (UC05 E2). Die Buchung bleibt unverändert.
            Anzeige.fehler(fehler.getMessage());
        }
    }

    // Schritt 6 und 7 (und E1): freie Zimmer für neuen Zeitraum, Belegungsart und Klasse zeigen.
    // Ein Klick auf ein Zimmer öffnet die Zusammenfassung mit dem neuen Preis.
    private void freieZimmerZeigen(String text) {
        try {
            List<Zimmer> zimmer = service.findeFreieZimmer(buchung.getBuchungsNr(),
                    anreise.getValue(), abreise.getValue(), belegungsart.getValue(), zimmerklasse.getValue());
            zeigeZimmerListe(zimmer, text,
                    "Im neuen Zeitraum ist kein passendes Zimmer frei. "
                            + "Bitte Zeitraum, Belegungsart oder Klasse ändern oder abbrechen.",
                    this::bestaetigen);
        } catch (IllegalArgumentException fehler) {
            Anzeige.fehler(fehler.getMessage());
        }
    }

    // E2 Schritt 5 und 6: freie, nicht gesperrte Ersatzzimmer für den restlichen Aufenthalt zeigen.
    private void ersatzzimmerZeigen() {
        try {
            List<Zimmer> zimmer = service.findeErsatzzimmerWegenDefekt(buchung.getBuchungsNr(), LocalDate.now());
            zeigeZimmerListe(zimmer, "Freie Ersatzzimmer für den restlichen Aufenthalt. Bitte ein Zimmer auswählen.",
                    "Zurzeit ist kein passendes Ersatzzimmer frei.",
                    this::ersatzzimmerBestaetigen);
        } catch (IllegalStateException | IllegalArgumentException fehler) {
            Anzeige.fehler(fehler.getMessage());
        }
    }

    // Zeigt eine Zimmerliste und merkt sich, was ein Klick auslösen soll.
    private void zeigeZimmerListe(List<Zimmer> zimmer, String text, String textWennLeer, Consumer<Zimmer> beiKlick) {
        zimmerListe.setItems(zimmer);
        zimmerListe.setVisible(!zimmer.isEmpty());
        zimmerHinweis.setText(zimmer.isEmpty() ? textWennLeer : text);
        beiZimmerKlick = beiKlick;
        zimmerBereich.setVisible(true);
    }

    // E2 Schritt 7: Der Mitarbeiter bestätigt den Zimmerwechsel in einem Dialog.
    private void ersatzzimmerBestaetigen(Zimmer ersatzzimmer) {
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle("Zimmerwechsel bestätigen");
        dialog.add(new Paragraph("Buchung Nr. " + buchung.getBuchungsNr() + " von "
                + buchung.getGast().getVollerName() + " wechselt von Zimmer "
                + buchung.getZimmer().getZimmerNr() + " in " + Anzeige.zimmer(ersatzzimmer) + "."));
        dialog.add(new Paragraph("Der Preis der Buchung bleibt gleich."));

        Button wechseln = new Button("Zimmer wechseln", klick -> {
            dialog.close();
            zimmerWechseln(ersatzzimmer);
        });
        wechseln.addThemeVariants(ButtonVariant.PRIMARY);
        Button abbrechen = new Button("Abbrechen", klick -> dialog.close());
        dialog.getFooter().add(abbrechen, wechseln);
        dialog.open();
    }

    // E2 Schritt 8 bis 10: Zimmerwechsel ausführen und mit neuer Zimmernummer bestätigen.
    private void zimmerWechseln(Zimmer ersatzzimmer) {
        try {
            Buchung geaendert = service.wechsleZimmerWegenDefekt(buchung.getBuchungsNr(), ersatzzimmer, LocalDate.now());
            Anzeige.erfolg("Zimmerwechsel durchgeführt: Buchung Nr. " + geaendert.getBuchungsNr()
                    + " ist jetzt in Zimmer " + geaendert.getZimmer().getZimmerNr() + ".");
            fertig();
        } catch (IllegalStateException | IllegalArgumentException fehler) {
            // z. B. Zimmer inzwischen vergeben: Liste neu laden
            Anzeige.fehler(fehler.getMessage());
            ersatzzimmerZeigen();
        }
    }

    // Schritt 7: Meldung mit dem neuen Gesamtpreis. Bei Preiswechsel mit Aufstellung pro Nacht (UC05 E1).
    private void zeigeErgebnis(BuchungMitPreisen ergebnis) {
        Buchung geaendert = ergebnis.buchung();
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle("Buchung Nr. " + geaendert.getBuchungsNr() + " geändert");
        dialog.add(new Paragraph(Anzeige.zimmer(geaendert.getZimmer())),
                new Paragraph("Zeitraum: " + Anzeige.zeitraum(geaendert.getAnreise(), geaendert.getAbreise())),
                new PreisaufstellungAnzeige(ergebnis.preise()));
        Button ok = new Button("OK", klick -> dialog.close());
        ok.addThemeVariants(ButtonVariant.PRIMARY);
        dialog.getFooter().add(ok);
        dialog.open();
    }

    // Abbruch: Die Buchung bleibt unverändert.
    private void abbrechen() {
        bearbeitung.setVisible(false);
        buchung = null;
        Anzeige.hinweis("Änderung abgebrochen. Die Buchung bleibt unverändert.");
    }

    // Nach dem Speichern: Maske schließen, Trefferliste mit dem neuen Stand zeigen.
    private void fertig() {
        bearbeitung.setVisible(false);
        buchung = null;
        auswahl.aktualisieren();
    }
}
