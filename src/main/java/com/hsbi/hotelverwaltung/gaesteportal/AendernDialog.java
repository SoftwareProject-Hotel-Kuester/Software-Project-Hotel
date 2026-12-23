// Leonard
package com.hsbi.hotelverwaltung.gaesteportal;

import com.hsbi.hotelverwaltung.buchung.Preisaufstellung;
import com.hsbi.hotelverwaltung.domain.Buchung;
import com.hsbi.hotelverwaltung.domain.Gast;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.datepicker.DatePicker;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import org.springframework.mail.MailException;

import java.time.LocalDate;

// Fenster zum Ändern des Zeitraums einer eigenen Buchung (UC19 ÄndereEigeneBuchung).
// Ablauf in zwei Klicks:
//   1. "Prüfen": Ist das Zimmer im neuen Zeitraum frei? Was kostet es dann? (Schritt 3 bis 5)
//   2. "Änderung bestätigen": speichern und Mail schicken (Schritt 6 und 7)
// Gespeichert wird erst beim zweiten Klick.
class AendernDialog extends Dialog {

    private final Gast gast;
    private final Buchung buchung;
    private final GaesteportalService gaesteportalService;
    private final Runnable nachDemSpeichern;

    private final DatePicker neueAnreise = new DatePicker("Neue Anreise");
    private final DatePicker neueAbreise = new DatePicker("Neue Abreise");
    private final Paragraph zusammenfassung = new Paragraph();
    private final Button bestaetigen = new Button("Änderung bestätigen", klick -> speichern());

    // Bekommt: den angemeldeten Gast, die Buchung, den Service und das, was nach dem
    // Speichern passieren soll (die Seite "Meine Buchungen" lädt dann ihre Tabelle neu).
    AendernDialog(Gast gast, Buchung buchung, GaesteportalService gaesteportalService, Runnable nachDemSpeichern) {
        this.gast = gast;
        this.buchung = buchung;
        this.gaesteportalService = gaesteportalService;
        this.nachDemSpeichern = nachDemSpeichern;

        // Schritt 2: Maske mit dem aktuellen Zeitraum.
        setHeaderTitle("Buchung Nr. " + buchung.getBuchungsNr() + " ändern");
        add(new Paragraph("Bisher: " + DatumUndPreisFormat.datum(buchung.getAnreise())
                + " bis " + DatumUndPreisFormat.datum(buchung.getAbreise())
                + ", " + DatumUndPreisFormat.preis(buchung.getGesamtpreis())));

        neueAnreise.setValue(buchung.getAnreise());
        neueAbreise.setValue(buchung.getAbreise());
        neueAnreise.setMin(LocalDate.now().plusDays(1));
        neueAbreise.setMin(LocalDate.now().plusDays(2));

        // Ändert der Gast ein Datum nach dem Prüfen, muss er erneut prüfen.
        neueAnreise.addValueChangeListener(e -> bestaetigen.setEnabled(false));
        neueAbreise.addValueChangeListener(e -> bestaetigen.setEnabled(false));

        add(neueAnreise, neueAbreise, zusammenfassung);

        Button pruefen = new Button("Prüfen", klick -> pruefen());
        bestaetigen.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        bestaetigen.setEnabled(false);

        // UC19 E1: Mit "Abbrechen" bleibt die Buchung unverändert.
        Button abbrechen = new Button("Abbrechen", klick -> close());

        getFooter().add(abbrechen, pruefen, bestaetigen);
    }

    // Schritt 3 bis 5: Neuen Zeitraum prüfen und neuen Preis anzeigen.
    private void pruefen() {
        try {
            Preisaufstellung preise = gaesteportalService.aenderungPruefen(gast, buchung.getBuchungsNr(),
                    neueAnreise.getValue(), neueAbreise.getValue(), LocalDate.now());
            zusammenfassung.setText("Das Zimmer ist frei. Neuer Gesamtpreis: "
                    + DatumUndPreisFormat.preis(preise.gesamtpreis()) + " für " + preise.anzahlNaechte()
                    + " Nächte. Bitte bestätige die Änderung.");
            bestaetigen.setEnabled(true);
        } catch (BuchungNichtGefundenException | IllegalStateException | IllegalArgumentException fehler) {
            // z. B. E1: Zimmer im neuen Zeitraum nicht frei. Der Gast kann ein anderes Datum wählen.
            zusammenfassung.setText(fehler.getMessage());
            bestaetigen.setEnabled(false);
        }
    }

    // Schritt 6 und 7: Änderung speichern, Fenster schließen, Erfolg melden.
    private void speichern() {
        try {
            gaesteportalService.aenderungSpeichern(gast, buchung.getBuchungsNr(),
                    neueAnreise.getValue(), neueAbreise.getValue(), LocalDate.now());
            // Grüne Erfolgsmeldung (SUCCESS).
            Notification.show("Buchung Nr. " + buchung.getBuchungsNr()
                    + " wurde geändert. Sie erhalten eine Bestätigung per E-Mail.")
                    .addThemeVariants(NotificationVariant.SUCCESS);
        } catch (BuchungNichtGefundenException | IllegalStateException | IllegalArgumentException fehler) {
            // Zum Beispiel ist das Zimmer seit dem Prüfen doch noch vergeben worden.
            zusammenfassung.setText(fehler.getMessage());
            bestaetigen.setEnabled(false);
            return;
        } catch (MailException fehler) {
            // Die Änderung ist gespeichert, nur die E-Mail ging nicht raus.
            Notification.show("Buchung Nr. " + buchung.getBuchungsNr()
                    + " wurde geändert. Die Bestätigungs-E-Mail konnte aber nicht verschickt werden.");
        }
        close();
        nachDemSpeichern.run();
    }
}
