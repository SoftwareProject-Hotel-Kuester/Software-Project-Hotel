// Philipp Fast
package com.hsbi.hotelverwaltung.mitarbeiter;

import com.hsbi.hotelverwaltung.domain.Adresse;
import com.hsbi.hotelverwaltung.domain.Mitarbeiter;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.confirmdialog.ConfirmDialog;
import com.vaadin.flow.component.datepicker.DatePicker;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.html.H4;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import com.vaadin.flow.component.textfield.TextField;

import java.util.Locale;

// Fenster "Mitarbeiter bearbeiten" (UC29). E-Mail und Rolle sind hier nicht änderbar:
// Die E-Mail ist der Anmeldename, die Rolle ändert man über "Rolle ändern" (UC30).
public class MitarbeiterBearbeitenDialog extends Dialog {

    private final MitarbeiterService mitarbeiterService;
    private final Mitarbeiter mitarbeiter;
    // Lädt nach dem Speichern die Tabelle der Seite neu.
    private final Runnable nachSpeichern;

    private final TextField vorname = new TextField("Vorname");
    private final TextField nachname = new TextField("Nachname");
    private final TextField email = new TextField("E-Mail");
    private final TextField telefon = new TextField("Telefon");
    private final TextField strasse = new TextField("Straße");
    private final TextField hausnummer = new TextField("Hausnummer");
    private final TextField plz = new TextField("PLZ");
    private final TextField ort = new TextField("Ort");
    private final TextField land = new TextField("Land");
    private final DatePicker eintrittsdatum = new DatePicker("Eintrittsdatum");
    private final DatePicker austrittsdatum = new DatePicker("Austrittsdatum");

    public MitarbeiterBearbeitenDialog(MitarbeiterService mitarbeiterService,
                                       Mitarbeiter mitarbeiter, Runnable nachSpeichern) {
        this.mitarbeiterService = mitarbeiterService;
        this.mitarbeiter = mitarbeiter;
        this.nachSpeichern = nachSpeichern;

        setHeaderTitle("Mitarbeiter bearbeiten");
        setWidth("600px");

        felderFuellen();
        add(new FormLayout(vorname, nachname, email, telefon, strasse, hausnummer,
                plz, ort, land, eintrittsdatum));

        // Abschnitt für den Austritt (UC29 E1).
        Button deaktivieren = new Button("Mitarbeiter deaktivieren", klick -> nachfragen());
        deaktivieren.addThemeVariants(ButtonVariant.ERROR);
        add(new H4("Austritt"), new FormLayout(austrittsdatum), deaktivieren);

        Button abbrechen = new Button("Abbrechen", klick -> close());
        Button speichern = new Button("Speichern", klick -> speichern());
        speichern.addThemeVariants(ButtonVariant.PRIMARY);
        getFooter().add(abbrechen, speichern);
    }

    // Zeigt die aktuellen Daten an. Ein Textfeld verträgt kein null, deshalb text().
    private void felderFuellen() {
        vorname.setValue(text(mitarbeiter.getVorname()));
        nachname.setValue(text(mitarbeiter.getNachname()));
        email.setValue(mitarbeiter.getEmail());
        email.setReadOnly(true);
        telefon.setValue(text(mitarbeiter.getTelefon()));

        // Testkonten haben zum Teil noch keine Adresse.
        Adresse adresse = mitarbeiter.getAdresse();
        if (adresse != null) {
            strasse.setValue(text(adresse.getStrasse()));
            hausnummer.setValue(text(adresse.getHausnummer()));
            plz.setValue(text(adresse.getPlz()));
            ort.setValue(text(adresse.getOrt()));
            land.setValue(text(adresse.getLand()));
        }

        eintrittsdatum.setLocale(Locale.GERMANY);
        eintrittsdatum.setValue(mitarbeiter.getEintrittsdatum());
        austrittsdatum.setLocale(Locale.GERMANY);
        austrittsdatum.setValue(mitarbeiter.getAustrittsdatum());
    }

    private String text(String wert) {
        return wert == null ? "" : wert;
    }

    private void speichern() {
        try {
            mitarbeiterService.bearbeiten(mitarbeiter.getPersonalNr(), new MitarbeiterDaten(
                    vorname.getValue(), nachname.getValue(), mitarbeiter.getEmail(),
                    telefon.getValue(), strasse.getValue(), hausnummer.getValue(),
                    plz.getValue(), ort.getValue(), land.getValue(),
                    eintrittsdatum.getValue(), mitarbeiter.getRolle()));
        } catch (IllegalArgumentException fehler) {
            zeigeFehler(fehler.getMessage());
            return;
        }
        fertig("Änderungen gespeichert.");
    }

    // Rückfrage vor dem Deaktivieren.
    private void nachfragen() {
        ConfirmDialog frage = new ConfirmDialog();
        frage.setHeader("Mitarbeiter deaktivieren?");
        frage.setText("Ab dem Austrittsdatum kann sich " + mitarbeiter.getVollerName()
                + " nicht mehr anmelden. Die Daten bleiben erhalten.");
        frage.setCancelable(true);
        frage.setCancelText("Abbrechen");
        frage.setConfirmText("Deaktivieren");
        frage.addConfirmListener(klick -> deaktivieren());
        frage.open();
    }

    // Speichert nur den Austritt, nicht die Änderungen in den Feldern darüber.
    private void deaktivieren() {
        try {
            mitarbeiterService.deaktivieren(mitarbeiter.getPersonalNr(), austrittsdatum.getValue());
        } catch (IllegalArgumentException | IllegalStateException fehler) {
            zeigeFehler(fehler.getMessage());
            return;
        }
        fertig("Austritt gespeichert.");
    }

    private void fertig(String meldung) {
        Notification.show(meldung).addThemeVariants(NotificationVariant.SUCCESS);
        close();
        nachSpeichern.run();
    }

    private void zeigeFehler(String text) {
        Notification.show(text, 5000, Notification.Position.MIDDLE)
                .addThemeVariants(NotificationVariant.ERROR);
    }
}
