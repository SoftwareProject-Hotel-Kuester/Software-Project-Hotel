package com.hsbi.hotelverwaltung.preis;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.datepicker.DatePicker;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import com.vaadin.flow.component.textfield.BigDecimalField;
import com.vaadin.flow.component.textfield.TextField;

import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

// Fenster "Neuen Preis festlegen". Gehört zu UC03 PflegePreise.
// Klasse und Belegungsart kommen aus dem gewählten Eintrag, eingegeben werden Nachtpreis und Startdatum.
public class PreisAnlegenDialog extends Dialog {

    private static final DateTimeFormatter DATUMSFORMAT = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private static final NumberFormat GELDFORMAT = NumberFormat.getCurrencyInstance(Locale.GERMANY);

    private final PreisService preisService;

    // Eintrag aus der Preisliste, daraus kommen Klasse und Belegungsart.
    private final Preis ausgewaehlterPreis;

    // Läuft nach dem Speichern, damit die Seite ihre Tabelle neu lädt.
    private final Runnable nachSpeichern;

    // Felder der Maske (UC03, Schritt 3). Klasse und Belegungsart werden nur angezeigt.
    private final TextField zimmerklasse = new TextField("Zimmerklasse");
    private final TextField belegungsart = new TextField("Belegungsart");
    // BigDecimalField: Zahlenfeld für Geldbeträge. DatePicker: Datumsfeld mit Kalender.
    private final BigDecimalField nachtpreis = new BigDecimalField("Nachtpreis (€)");
    private final DatePicker gueltigAb = new DatePicker("Gültig ab");

    // Baut das Fenster auf (UC03, Schritt 3). Geöffnet wird es erst mit open().
    public PreisAnlegenDialog(PreisService preisService, Preis ausgewaehlterPreis, Runnable nachSpeichern) {
        this.preisService = preisService;
        this.ausgewaehlterPreis = ausgewaehlterPreis;
        this.nachSpeichern = nachSpeichern;

        setHeaderTitle("Neuen Preis festlegen");

        // Schritt 1: Klasse und Belegungsart nur anzeigen (setReadOnly).
        zimmerklasse.setValue(ausgewaehlterPreis.getZimmerklasse().getBezeichnung());
        zimmerklasse.setReadOnly(true);
        belegungsart.setValue(ausgewaehlterPreis.getBelegungsart().getBezeichnung());
        belegungsart.setReadOnly(true);

        // Schritt 2: Pflichtfeld Nachtpreis, darunter als Hilfe der bisherige Preis.
        nachtpreis.setRequiredIndicatorVisible(true);
        nachtpreis.setHelperText("Bisher: " + GELDFORMAT.format(ausgewaehlterPreis.getNachtpreis()));

        // Schritt 3: Datum im deutschen Format, frühestens heute (ein Preis für die Vergangenheit ergibt keinen Sinn).
        gueltigAb.setLocale(Locale.GERMANY);
        gueltigAb.setMin(LocalDate.now());
        gueltigAb.setRequiredIndicatorVisible(true);

        FormLayout formular = new FormLayout(zimmerklasse, belegungsart, nachtpreis, gueltigAb);
        add(formular);

        // Schritt 4: "Abbrechen" schließt ohne Speichern, "Bestätigen" schließt UC03 Schritt 3 ab.
        Button abbrechen = new Button("Abbrechen", klick -> close());
        Button bestaetigen = new Button("Bestätigen", klick -> bestaetigen());
        bestaetigen.addThemeVariants(ButtonVariant.PRIMARY);
        getFooter().add(abbrechen, bestaetigen);
    }

    // Klick auf "Bestätigen" (UC03, Schritte 3 und 4): Eingaben prüfen, dann speichern
    // oder erst die Rückfrage aus E1 zeigen, wenn am Startdatum noch ein alter Preis gilt.
    private void bestaetigen() {
        // Schritt 1: Leere Felder liefern null, das würde später abstürzen.
        if (nachtpreis.getValue() == null || gueltigAb.getValue() == null) {
            zeigeFehler("Bitte alle Felder ausfüllen.");
            return;
        }

        // Schritt 2: Vergangenheit noch einmal prüfen, weil man das Datum auch eintippen kann.
        if (gueltigAb.getValue().isBefore(LocalDate.now())) {
            zeigeFehler("Der neue Preis kann frühestens ab heute gelten.");
            return;
        }

        // Schritt 3: Darf der Preis an diesem Tag beginnen (UC03, Schritt 4)? Sonst sofort Fehler, ohne Rückfrage.
        try {
            preisService.pruefeNeuenStart(ausgewaehlterPreis.getZimmerklasse(),
                    ausgewaehlterPreis.getBelegungsart(), gueltigAb.getValue());
        } catch (IllegalArgumentException fehler) {
            zeigeFehler(fehler.getMessage());
            return;
        }

        // Schritt 4: Ohne alten Preis direkt speichern, sonst erst nachfragen (UC03, E1 Schritt 5).
        Preis alterPreis = preisService.preisAmTag(ausgewaehlterPreis.getZimmerklasse(),
                ausgewaehlterPreis.getBelegungsart(), gueltigAb.getValue());
        if (alterPreis == null) {
            speichern();
        } else {
            zeigeRueckfrage(alterPreis);
        }
    }

    // Rückfrage, ob der alte Preis am Vortag des neuen enden soll (UC03, E1 Schritte 5 und 6).
    private void zeigeRueckfrage(Preis alterPreis) {
        Dialog rueckfrage = new Dialog();
        rueckfrage.setHeaderTitle("Bisherigen Preis beenden?");

        LocalDate letzterTag = gueltigAb.getValue().minusDays(1);
        rueckfrage.add(new Paragraph("Für " + alterPreis.getZimmerklasse().getBezeichnung() + " / "
                + alterPreis.getBelegungsart().getBezeichnung() + " gilt bisher "
                + GELDFORMAT.format(alterPreis.getNachtpreis()) + " ab "
                + alterPreis.getGueltigAb().format(DATUMSFORMAT) + "."));
        rueckfrage.add(new Paragraph("Dieser Preis endet am " + letzterTag.format(DATUMSFORMAT)
                + ". Der neue Preis gilt ab " + gueltigAb.getValue().format(DATUMSFORMAT) + ". Fortfahren?"));

        // "Abbrechen" schließt nur die Rückfrage, die Eingaben bleiben stehen.
        Button abbrechen = new Button("Abbrechen", klick -> rueckfrage.close());
        Button bestaetigen = new Button("Bestätigen", klick -> {
            rueckfrage.close();
            speichern();
        });
        bestaetigen.addThemeVariants(ButtonVariant.PRIMARY);
        rueckfrage.getFooter().add(abbrechen, bestaetigen);

        rueckfrage.open();
    }

    // Speichert den neuen Preis (UC03, Schritt 5 bzw. E1 Schritt 7). Der Service beendet einen alten Preis selbst.
    private void speichern() {
        try {
            Preis neuerPreis = preisService.preisAnlegen(ausgewaehlterPreis.getZimmerklasse(),
                    ausgewaehlterPreis.getBelegungsart(), nachtpreis.getValue(), gueltigAb.getValue());

            Notification erfolg = Notification.show("Neuer Preis " + GELDFORMAT.format(neuerPreis.getNachtpreis())
                    + " ab " + neuerPreis.getGueltigAb().format(DATUMSFORMAT) + " gespeichert.");
            erfolg.addThemeVariants(NotificationVariant.SUCCESS);
            close();
            nachSpeichern.run();
        } catch (IllegalArgumentException fehler) {
            // Das Fenster bleibt offen, damit das Datum geändert werden kann.
            zeigeFehler(fehler.getMessage());
        }
    }

    // Zeigt eine rote Meldung 5 Sekunden lang in der Mitte, also direkt über dem Fenster.
    private void zeigeFehler(String text) {
        Notification meldung = Notification.show(text, 5000, Notification.Position.MIDDLE);
        meldung.addThemeVariants(NotificationVariant.ERROR);
    }
}
