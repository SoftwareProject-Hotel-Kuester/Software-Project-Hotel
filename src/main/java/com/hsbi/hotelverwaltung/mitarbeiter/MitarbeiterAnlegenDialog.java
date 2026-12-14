// Philipp Fast
package com.hsbi.hotelverwaltung.mitarbeiter;

import com.hsbi.hotelverwaltung.domain.Benutzer;
import com.hsbi.hotelverwaltung.domain.Rolle;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.datepicker.DatePicker;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.component.textfield.EmailField;
import com.vaadin.flow.component.textfield.TextField;
import org.springframework.mail.MailException;

import java.time.LocalDate;
import java.util.Locale;
import java.util.Optional;

// Fenster "Mitarbeiter anlegen" (UC28). Ein Passwort wird hier nicht abgefragt,
// das legt die neue Person selbst über den Link in der Mail fest.
public class MitarbeiterAnlegenDialog extends Dialog {

    private final MitarbeiterService mitarbeiterService;
    // Lädt nach dem Speichern die Tabelle der Seite neu.
    private final Runnable nachSpeichern;

    private final TextField vorname = new TextField("Vorname");
    private final TextField nachname = new TextField("Nachname");
    private final EmailField email = new EmailField("E-Mail");
    private final TextField telefon = new TextField("Telefon");
    private final TextField strasse = new TextField("Straße");
    private final TextField hausnummer = new TextField("Hausnummer");
    private final TextField plz = new TextField("PLZ");
    private final TextField ort = new TextField("Ort");
    private final TextField land = new TextField("Land");
    private final DatePicker eintrittsdatum = new DatePicker("Eintrittsdatum");
    private final Select<Rolle> rolle = new Select<>();

    public MitarbeiterAnlegenDialog(MitarbeiterService mitarbeiterService, Runnable nachSpeichern) {
        this.mitarbeiterService = mitarbeiterService;
        this.nachSpeichern = nachSpeichern;

        setHeaderTitle("Mitarbeiter anlegen");
        setWidth("600px");

        rolle.setLabel("Rolle");
        rolle.setItems(Rolle.values());
        rolle.setItemLabelGenerator(Rolle::getBezeichnung);
        // Vorauswahl mit den wenigsten Rechten.
        rolle.setValue(Rolle.MITARBEITER);

        eintrittsdatum.setLocale(Locale.GERMANY);
        eintrittsdatum.setValue(LocalDate.now());
        land.setPlaceholder("Deutschland");

        // Sternchen an den Pflichtfeldern. Geprüft wird im Service.
        vorname.setRequiredIndicatorVisible(true);
        nachname.setRequiredIndicatorVisible(true);
        email.setRequiredIndicatorVisible(true);
        strasse.setRequiredIndicatorVisible(true);
        hausnummer.setRequiredIndicatorVisible(true);
        plz.setRequiredIndicatorVisible(true);
        ort.setRequiredIndicatorVisible(true);
        eintrittsdatum.setRequiredIndicatorVisible(true);

        add(new FormLayout(vorname, nachname, email, telefon, strasse, hausnummer,
                plz, ort, land, eintrittsdatum, rolle));

        Button abbrechen = new Button("Abbrechen", klick -> close());
        Button anlegen = new Button("Anlegen", klick -> speichern());
        anlegen.addThemeVariants(ButtonVariant.PRIMARY);
        getFooter().add(abbrechen, anlegen);
    }

    private void speichern() {
        // UC28 E1: sagen, wem die Adresse schon gehört.
        if (!email.getValue().isBlank()) {
            Optional<Benutzer> besitzer = mitarbeiterService.findeNachEmail(email.getValue());
            if (besitzer.isPresent()) {
                zeigeFehler("Die E-Mail-Adresse gehört bereits zu " + besitzer.get().getVollerName() + ".");
                return;
            }
        }

        try {
            mitarbeiterService.anlegen(new MitarbeiterDaten(vorname.getValue(), nachname.getValue(),
                    email.getValue(), telefon.getValue(), strasse.getValue(), hausnummer.getValue(),
                    plz.getValue(), ort.getValue(), land.getValue(),
                    eintrittsdatum.getValue(), rolle.getValue()));
        } catch (IllegalArgumentException fehler) {
            zeigeFehler(fehler.getMessage());
            return;
        } catch (MailException fehler) {
            zeigeFehler("Die Einladung konnte nicht verschickt werden. Es wurde nichts gespeichert.");
            return;
        }

        Notification.show("Mitarbeiter angelegt, die Einladung ist verschickt.")
                .addThemeVariants(NotificationVariant.SUCCESS);
        close();
        nachSpeichern.run();
    }

    private void zeigeFehler(String text) {
        Notification.show(text, 5000, Notification.Position.MIDDLE)
                .addThemeVariants(NotificationVariant.ERROR);
    }
}