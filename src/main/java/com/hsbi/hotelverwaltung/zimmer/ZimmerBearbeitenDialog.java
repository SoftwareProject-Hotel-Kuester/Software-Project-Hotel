package com.hsbi.hotelverwaltung.zimmer;

import com.hsbi.hotelverwaltung.domain.Belegungsart;
import com.hsbi.hotelverwaltung.domain.Buchung;
import com.hsbi.hotelverwaltung.domain.Zimmer;
import com.hsbi.hotelverwaltung.domain.Zimmerklasse;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import com.vaadin.flow.component.textfield.IntegerField;

import java.time.format.DateTimeFormatter;
import java.util.List;

// Fenster "Zimmer bearbeiten". Gehört zu UC02 ÄndereZimmer.
// Wie "Zimmer anlegen", aber mit eingetragenen Werten. Ändern lassen sich nur Belegungsart und Klasse.
public class ZimmerBearbeitenDialog extends Dialog {

    private static final DateTimeFormatter DATUMSFORMAT = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private final ZimmerService zimmerService;

    // Das Zimmer, das bearbeitet wird.
    private final Zimmer zimmer;

    // Läuft nach dem Speichern, damit die Seite ihre Tabelle neu lädt.
    private final Runnable nachSpeichern;

    // Felder der Maske (UC02, Schritt 4).
    private final IntegerField zimmerNr = new IntegerField("Zimmernummer");
    private final IntegerField etage = new IntegerField("Etage");
    private final ComboBox<Belegungsart> belegungsart = new ComboBox<>("Belegungsart");
    private final ComboBox<Zimmerklasse> zimmerklasse = new ComboBox<>("Zimmerklasse");

    // Baut das Fenster mit den aktuellen Werten auf (UC02, Schritt 4). Geöffnet wird es erst mit open().
    public ZimmerBearbeitenDialog(ZimmerService zimmerService, Zimmer zimmer, Runnable nachSpeichern) {
        this.zimmerService = zimmerService;
        this.zimmer = zimmer;
        this.nachSpeichern = nachSpeichern;

        setHeaderTitle("Zimmer " + zimmer.getZimmerNr() + " bearbeiten");

        // Schritt 1: Nummer und Etage nur anzeigen (setReadOnly). An der Nummer hängen die Buchungen.
        zimmerNr.setValue(zimmer.getZimmerNr());
        zimmerNr.setReadOnly(true);
        etage.setValue(zimmer.getEtage());
        etage.setReadOnly(true);

        // Schritt 2: Auswahllisten füllen und den aktuellen Wert vorauswählen.
        belegungsart.setItems(Belegungsart.values());
        belegungsart.setItemLabelGenerator(Belegungsart::getBezeichnung);
        belegungsart.setRequiredIndicatorVisible(true);
        belegungsart.setValue(zimmer.getBelegungsart());
        zimmerklasse.setItems(Zimmerklasse.values());
        zimmerklasse.setItemLabelGenerator(Zimmerklasse::getBezeichnung);
        zimmerklasse.setRequiredIndicatorVisible(true);
        zimmerklasse.setValue(zimmer.getZimmerklasse());

        FormLayout formular = new FormLayout(zimmerNr, etage, belegungsart, zimmerklasse);
        add(formular);

        // Schritt 3: "Bestätigen" schließt UC02, Schritt 5 ab.
        Button abbrechen = new Button("Abbrechen", klick -> close());
        Button bestaetigen = new Button("Bestätigen", klick -> bestaetigen());
        bestaetigen.addThemeVariants(ButtonVariant.PRIMARY);
        getFooter().add(abbrechen, bestaetigen);
    }

    // Klick auf "Bestätigen" (UC02, Schritte 5 und 6): ohne künftige Buchungen speichern, sonst erst nachfragen.
    private void bestaetigen() {
        // Schritt 1: Ohne Belegungsart und Klasse kann kein Preis berechnet werden (UC05).
        if (belegungsart.getValue() == null || zimmerklasse.getValue() == null) {
            Notification fehlt = Notification.show("Bitte Belegungsart und Zimmerklasse auswählen.");
            fehlt.addThemeVariants(NotificationVariant.ERROR);
            return;
        }

        try {
            // Schritt 2: Künftige Buchungen holen (UC02, Schritt 6).
            List<Buchung> kuenftigeBuchungen = zimmerService.kuenftigeBuchungen(zimmer.getZimmerNr());

            // Schritt 3: Keine → speichern (Schritt 7). Sonst Rückfrage (E1).
            if (kuenftigeBuchungen.isEmpty()) {
                speichern();
            } else {
                zeigeRueckfrage(kuenftigeBuchungen);
            }
        } catch (IllegalArgumentException fehler) {
            // Zum Beispiel: Das Zimmer wurde inzwischen gelöscht.
            Notification meldung = Notification.show(fehler.getMessage());
            meldung.addThemeVariants(NotificationVariant.ERROR);
        }
    }

    // Zeigt die künftigen Buchungen und fragt, ob die Änderung trotzdem gelten soll (UC02, E1 und E2).
    private void zeigeRueckfrage(List<Buchung> kuenftigeBuchungen) {
        Dialog rueckfrage = new Dialog();
        rueckfrage.setHeaderTitle("Künftige Buchungen vorhanden");

        // Schritt 1: Buchungen behalten ihren Preis, weil jede ihren Gesamtpreis selbst speichert.
        rueckfrage.add(new Paragraph("Für Zimmer " + zimmer.getZimmerNr() + " gibt es künftige Buchungen. "
                + "Diese behalten ihren bisherigen Preis. Soll die Änderung trotzdem gelten?"));

        // Schritt 2: Buchungen als kleine Tabelle (UC02, E1 Schritt 7).
        Grid<Buchung> buchungsTabelle = new Grid<>();
        buchungsTabelle.addColumn(buchung -> buchung.getBuchungsNr()).setHeader("Buchungs-Nr.");
        buchungsTabelle.addColumn(buchung -> buchung.getGast().getVollerName()).setHeader("Gast");
        buchungsTabelle.addColumn(buchung -> buchung.getAnreise().format(DATUMSFORMAT)).setHeader("Anreise");
        buchungsTabelle.addColumn(buchung -> buchung.getAbreise().format(DATUMSFORMAT)).setHeader("Abreise");
        buchungsTabelle.setItems(kuenftigeBuchungen);
        buchungsTabelle.setAllRowsVisible(true);
        rueckfrage.add(buchungsTabelle);

        // Schritt 3: E2 "Abbrechen" schließt beide Fenster ohne Änderung, E1 "Trotzdem ändern" speichert.
        Button abbrechen = new Button("Abbrechen", klick -> {
            rueckfrage.close();
            close();
        });
        Button trotzdemAendern = new Button("Trotzdem ändern", klick -> {
            rueckfrage.close();
            speichern();
        });
        trotzdemAendern.addThemeVariants(ButtonVariant.PRIMARY);
        rueckfrage.getFooter().add(abbrechen, trotzdemAendern);

        rueckfrage.open();
    }

    // Speichert die Änderung (UC02, Schritt 7 bzw. E1 Schritt 9), meldet Erfolg und lässt die Seite neu laden.
    private void speichern() {
        try {
            Zimmer geaendertesZimmer = zimmerService.zimmerAendern(
                    zimmer.getZimmerNr(), belegungsart.getValue(), zimmerklasse.getValue());

            Notification erfolg = Notification.show("Zimmer " + geaendertesZimmer.getZimmerNr() + " wurde geändert.");
            erfolg.addThemeVariants(NotificationVariant.SUCCESS);
            close();
            nachSpeichern.run();
        } catch (IllegalArgumentException fehler) {
            // Fehler zeigen, das Fenster bleibt offen.
            Notification meldung = Notification.show(fehler.getMessage());
            meldung.addThemeVariants(NotificationVariant.ERROR);
        }
    }
}
