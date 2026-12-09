package com.hsbi.hotelverwaltung.zimmer;

import com.hsbi.hotelverwaltung.domain.Belegungsart;
import com.hsbi.hotelverwaltung.domain.Zimmer;
import com.hsbi.hotelverwaltung.domain.Zimmerklasse;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import com.vaadin.flow.component.textfield.IntegerField;

// Fenster "Zimmer anlegen". Gehört zu UC01 LegeZimmerAn.
// Eingegeben werden Nummer, Etage, Belegungsart und Klasse, gespeichert wird über den ZimmerService.
// extends Dialog: ein Fenster über der aktuellen Seite. Jede Seite öffnet es mit new ZimmerAnlegenDialog(...).open().
public class ZimmerAnlegenDialog extends Dialog {

    private final ZimmerService zimmerService;

    // Läuft nach dem Speichern, damit die Seite ihre Tabelle neu lädt.
    // Runnable: eine Methode ohne Parameter und Rückgabe, die man weitergeben kann.
    private final Runnable nachSpeichern;

    // Felder der Maske (UC01, Schritt 3). IntegerField nimmt nur ganze Zahlen an.
    private final IntegerField zimmerNr = new IntegerField("Zimmernummer");
    private final IntegerField etage = new IntegerField("Etage");
    // ComboBox: Auswahlliste mit genau einem Wert.
    private final ComboBox<Belegungsart> belegungsart = new ComboBox<>("Belegungsart");
    private final ComboBox<Zimmerklasse> zimmerklasse = new ComboBox<>("Zimmerklasse");

    // Baut das Fenster auf (UC01, Schritt 2). Geöffnet wird es erst mit open().
    public ZimmerAnlegenDialog(ZimmerService zimmerService, Runnable nachSpeichern) {
        this.zimmerService = zimmerService;
        this.nachSpeichern = nachSpeichern;

        setHeaderTitle("Zimmer anlegen");

        // Schritt 1: Pflichtfelder mit Sternchen. Mindestwerte wie im ZimmerService (Nummer > 0, Etage >= 0).
        zimmerNr.setRequiredIndicatorVisible(true);
        zimmerNr.setMin(1);
        etage.setRequiredIndicatorVisible(true);
        etage.setMin(0);
        etage.setHelperText("0 = Erdgeschoss");

        // Schritt 2: Auswahllisten füllen. setItemLabelGenerator zeigt "Doppelzimmer" statt "DOPPEL".
        belegungsart.setItems(Belegungsart.values());
        belegungsart.setItemLabelGenerator(Belegungsart::getBezeichnung);
        belegungsart.setRequiredIndicatorVisible(true);
        zimmerklasse.setItems(Zimmerklasse.values());
        zimmerklasse.setItemLabelGenerator(Zimmerklasse::getBezeichnung);
        zimmerklasse.setRequiredIndicatorVisible(true);

        // Schritt 3: FormLayout ordnet die Felder in Spalten an.
        FormLayout formular = new FormLayout(zimmerNr, etage, belegungsart, zimmerklasse);
        add(formular);

        // Schritt 4: "Abbrechen" schließt ohne Speichern, "Zimmer anlegen" bestätigt (UC01, Schritt 3).
        Button abbrechen = new Button("Abbrechen", klick -> close());
        Button anlegen = new Button("Zimmer anlegen", klick -> zimmerAnlegen());
        anlegen.addThemeVariants(ButtonVariant.PRIMARY);
        getFooter().add(abbrechen, anlegen);
    }

    // Klick auf "Zimmer anlegen" (UC01, Schritte 3 bis 5 und E1): Service prüft und speichert, dann Meldung.
    private void zimmerAnlegen() {
        // Schritt 1: Leere Felder liefern null, das würde beim Umwandeln in eine Zahl abstürzen.
        if (zimmerNr.getValue() == null || etage.getValue() == null
                || belegungsart.getValue() == null || zimmerklasse.getValue() == null) {
            Notification fehlt = Notification.show("Bitte alle Felder ausfüllen.");
            fehlt.addThemeVariants(NotificationVariant.ERROR);
            return;
        }

        try {
            // Schritt 2: Service prüft die Nummer (UC01, Schritt 4) und speichert "zu reinigen" (Schritt 5).
            Zimmer neuesZimmer = zimmerService.zimmerAnlegen(
                    zimmerNr.getValue(), etage.getValue(),
                    belegungsart.getValue(), zimmerklasse.getValue());

            // Schritt 3: Erfolg melden, Fenster schließen, Seite neu laden lassen.
            Notification erfolg = Notification.show("Zimmer " + neuesZimmer.getZimmerNr() + " wurde angelegt.");
            erfolg.addThemeVariants(NotificationVariant.SUCCESS);
            close();
            nachSpeichern.run();
        } catch (IllegalArgumentException fehler) {
            // E1 oder ungültige Eingabe: Meldung zeigen, Fenster und Eingaben bleiben zum Korrigieren.
            Notification meldung = Notification.show(fehler.getMessage());
            meldung.addThemeVariants(NotificationVariant.ERROR);
        }
    }
}
