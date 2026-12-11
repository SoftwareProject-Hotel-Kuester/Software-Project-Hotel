package com.hsbi.hotelverwaltung.zimmer;

import com.hsbi.hotelverwaltung.domain.Belegungsart;
import com.hsbi.hotelverwaltung.domain.Zimmer;
import com.hsbi.hotelverwaltung.domain.Zimmerklasse;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import com.vaadin.flow.component.radiobutton.RadioButtonGroup;
import com.vaadin.flow.component.radiobutton.RadioGroupVariant;
import com.vaadin.flow.component.textfield.IntegerField;

// Fenster "Zimmer anlegen". Gehört zu UC01 LegeZimmerAn.
// Die Hotelleitung gibt hier Zimmernummer, Etage, Klasse und Belegungsart ein
// und bestätigt. Das Speichern selbst übernimmt der ZimmerService.
//
// extends Dialog: ein Fenster, das sich über die aktuelle Seite legt.
// Es ist an keine bestimmte Seite gebunden. Jede Seite kann es mit
// new ZimmerAnlegenDialog(...).open() öffnen.
public class ZimmerAnlegenDialog extends Dialog {

    // Über den Service wird das Zimmer geprüft und gespeichert (View → Service → Datenbank).
    private final ZimmerService zimmerService;

    // Wird nach dem erfolgreichen Speichern aufgerufen, z. B. damit die Seite ihre Tabelle neu lädt.
    // Runnable ist eine Methode ohne Parameter und ohne Rückgabewert, die man weitergeben kann.
    private final Runnable nachSpeichern;

    // Eingabefelder der Maske (UC01, Schritt 3).
    // IntegerField: Eingabefeld, das nur ganze Zahlen annimmt.
    private final IntegerField zimmerNr = new IntegerField("Zimmernummer");
    private final IntegerField etage = new IntegerField("Etage");
    // RadioButtonGroup: Auswahlknöpfe, von denen genau einer gewählt ist.
    // Alle Werte sind sofort sichtbar, ein Klick genügt (statt Liste aufklappen und wählen).
    private final RadioButtonGroup<Zimmerklasse> zimmerklasse = new RadioButtonGroup<>("Zimmerklasse");
    private final RadioButtonGroup<Belegungsart> belegungsart = new RadioButtonGroup<>("Belegungsart");

    // Baut das Fenster mit allen Feldern und Buttons auf (UC01, Schritt 2: Maske öffnen).
    // Bekommt: den ZimmerService und die Methode, die nach dem Speichern laufen soll.
    // Gibt nichts zurück. Geöffnet wird das Fenster erst mit open().
    public ZimmerAnlegenDialog(ZimmerService zimmerService, Runnable nachSpeichern) {
        this.zimmerService = zimmerService;
        this.nachSpeichern = nachSpeichern;

        setHeaderTitle("Zimmer anlegen");

        // Schritt 1: Zahlenfelder vorbereiten.
        // Das Sternchen zeigt der Hotelleitung, dass alle Felder Pflicht sind.
        // Die Mindestwerte passen zu den Regeln im ZimmerService (Nummer > 0, Etage >= 0).
        zimmerNr.setRequiredIndicatorVisible(true);
        zimmerNr.setMin(1);
        etage.setRequiredIndicatorVisible(true);
        etage.setMin(0);
        etage.setHelperText("0 = Erdgeschoss");

        // Schritt 2: Auswahlknöpfe mit allen Klassen und Belegungsarten füllen.
        // setItemLabelGenerator legt fest, welcher Text dasteht:
        // "Doppelzimmer" statt des Enum-Namens "DOPPEL".
        zimmerklasse.setItems(Zimmerklasse.values());
        zimmerklasse.setItemLabelGenerator(Zimmerklasse::getBezeichnung);
        zimmerklasse.setRequiredIndicatorVisible(true);
        belegungsart.setItems(Belegungsart.values());
        belegungsart.setItemLabelGenerator(Belegungsart::getBezeichnung);
        belegungsart.setRequiredIndicatorVisible(true);
        // AURA_HORIZONTAL: Die drei Knöpfe stehen nebeneinander statt untereinander, das Fenster bleibt niedrig.
        zimmerklasse.addThemeVariants(RadioGroupVariant.AURA_HORIZONTAL);
        belegungsart.addThemeVariants(RadioGroupVariant.AURA_HORIZONTAL);

        // Schritt 3: Felder in ein Formular setzen.
        // FormLayout ordnet die Felder ordentlich untereinander an.
        FormLayout formular = new FormLayout(zimmerNr, etage, zimmerklasse, belegungsart);
        add(formular);

        // Schritt 4: Buttons unten im Fenster.
        // "Abbrechen" schließt das Fenster, ohne etwas zu speichern.
        Button abbrechen = new Button("Abbrechen", klick -> close());
        abbrechen.addThemeVariants(ButtonVariant.TERTIARY);
        // "Speichern & nächstes" speichert und leert nur die Zimmernummer.
        // Etage, Klasse und Belegungsart bleiben stehen, denn oft legt man mehrere ähnliche Zimmer hintereinander an.
        Button speichernUndNaechstes = new Button("Speichern & nächstes", klick -> {
            if (zimmerAnlegen()) {
                // clear() leert das Feld. setInvalid(false) entfernt die rote Pflichtfeld-Meldung,
                // die sonst sofort beim leeren Feld erscheinen würde.
                zimmerNr.clear();
                zimmerNr.setInvalid(false);
                zimmerNr.focus();
            }
        });
        // "Zimmer anlegen" bestätigt die Eingabe (UC01, Ende von Schritt 3) und schließt das Fenster.
        Button anlegen = new Button("Zimmer anlegen", klick -> {
            if (zimmerAnlegen()) {
                close();
            }
        });
        anlegen.addThemeVariants(ButtonVariant.PRIMARY);
        getFooter().add(abbrechen, speichernUndNaechstes, anlegen);
    }

    // Wird beim Klick auf einen der beiden Speichern-Buttons aufgerufen (UC01, Schritte 3 bis 5 und E1).
    // Liest die Eingaben, lässt das Zimmer vom ZimmerService prüfen und speichern
    // und zeigt eine Erfolgs- oder Fehlermeldung.
    // Bekommt: nichts (die Werte stehen in den Feldern).
    // Gibt zurück: true, wenn das Zimmer gespeichert wurde, sonst false.
    private boolean zimmerAnlegen() {
        // Schritt 1: Sind alle Felder ausgefüllt?
        // Ein leeres Feld liefert null. Ohne diese Prüfung würde das Programm
        // beim Umwandeln von null in eine Zahl abstürzen.
        if (zimmerNr.getValue() == null || etage.getValue() == null
                || belegungsart.getValue() == null || zimmerklasse.getValue() == null) {
            Notification fehlt = Notification.show("Bitte alle Felder ausfüllen.");
            fehlt.addThemeVariants(NotificationVariant.ERROR);
            return false;
        }

        // Schritt 2: E1 – Ist die Nummer schon vergeben? Dann steht der Fehler rot direkt am Feld,
        // damit die Hotelleitung sofort sieht, was sie ändern muss.
        if (zimmerService.zimmerNummerIstVergeben(zimmerNr.getValue())) {
            zimmerNr.setErrorMessage("Zimmer " + zimmerNr.getValue() + " gibt es schon.");
            zimmerNr.setInvalid(true);
            return false;
        }

        try {
            // Schritt 3: Der Service prüft die Eingaben noch einmal (UC01, Schritt 4)
            // und speichert das Zimmer mit dem Status "zu reinigen" (UC01, Schritt 5).
            Zimmer neuesZimmer = zimmerService.zimmerAnlegen(
                    zimmerNr.getValue(), etage.getValue(),
                    belegungsart.getValue(), zimmerklasse.getValue());

            // Schritt 4: Erfolgsmeldung anzeigen und der Seite Bescheid geben,
            // z. B. damit sie ihre Tabelle neu lädt.
            Notification erfolg = Notification.show("Zimmer " + neuesZimmer.getZimmerNr() + " wurde angelegt.");
            erfolg.addThemeVariants(NotificationVariant.SUCCESS);
            nachSpeichern.run();
            return true;
        } catch (IllegalArgumentException fehler) {
            // Ungültige Eingabe, z. B. Etage -1: Meldung des Service anzeigen.
            // Das Fenster bleibt offen und die Eingaben bleiben stehen, damit die Hotelleitung sie korrigieren kann.
            Notification meldung = Notification.show(fehler.getMessage());
            meldung.addThemeVariants(NotificationVariant.ERROR);
            return false;
        }
    }
}
