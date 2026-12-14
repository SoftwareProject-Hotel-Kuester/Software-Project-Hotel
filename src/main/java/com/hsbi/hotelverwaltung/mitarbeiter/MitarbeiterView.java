// Philipp Fast
package com.hsbi.hotelverwaltung.mitarbeiter;

import com.hsbi.hotelverwaltung.domain.Mitarbeiter;
import com.hsbi.hotelverwaltung.domain.Rolle;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.value.ValueChangeMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import com.hsbi.hotelverwaltung.layout.MitarbeiterLayout;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import jakarta.annotation.security.RolesAllowed;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;

/**
 * Seite "Mitarbeiter & Rollen" der Hotelleitung (UC28 bis UC30).
 */
@Route(value = "verwaltung/mitarbeiter", layout = MitarbeiterLayout.class)
@PageTitle("Mitarbeiter & Rollen | Hotel Sparrenhof")
@RolesAllowed("HOTELLEITUNG")
public class MitarbeiterView extends VerticalLayout {

    private final MitarbeiterService mitarbeiterService;
    private final Grid<Mitarbeiter> tabelle = new Grid<>();
    private final TextField suche = new TextField();
    private static final DateTimeFormatter DATUMSFORMAT = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    public MitarbeiterView(MitarbeiterService mitarbeiterService) {
        this.mitarbeiterService = mitarbeiterService;

        tabelle.addColumn(Mitarbeiter::getPersonalNr).setHeader("Personalnr.");
        tabelle.addColumn(Mitarbeiter::getVollerName).setHeader("Name");
        tabelle.addColumn(Mitarbeiter::getEmail).setHeader("E-Mail").setAutoWidth(true);
        tabelle.addColumn(m -> m.getRolle().getBezeichnung()).setHeader("Rolle");
        tabelle.addColumn(this::statusText).setHeader("Status");
        // Pro Zeile die Buttons zum Bearbeiten (UC29) und zum Ändern der Rolle (UC30).
        tabelle.addComponentColumn(mitarbeiter -> new HorizontalLayout(
                        new Button("Bearbeiten", klick -> new MitarbeiterBearbeitenDialog(
                                mitarbeiterService, mitarbeiter, this::tabelleAktualisieren).open()),
                        new Button("Rolle ändern", klick -> zeigeRollenDialog(mitarbeiter))))
                .setHeader("Aktion").setAutoWidth(true).setFlexGrow(0);

        Button anlegen = new Button("Mitarbeiter anlegen", klick ->
                new MitarbeiterAnlegenDialog(mitarbeiterService, this::tabelleAktualisieren).open());
        anlegen.addThemeVariants(ButtonVariant.PRIMARY);

        suche.setPlaceholder("Name oder E-Mail suchen");
        suche.setWidth("300px");
        suche.setClearButtonVisible(true);
        // LAZY: sucht erst, wenn man kurz aufhört zu tippen.
        suche.setValueChangeMode(ValueChangeMode.LAZY);
        suche.addValueChangeListener(aenderung -> tabelleAktualisieren());

        add(new H2("Mitarbeiter & Rollen"), anlegen, suche, tabelle);
        tabelleAktualisieren();
    }

    // Die Reihenfolge zählt: Wer ausgeschieden ist, wird auch dann so angezeigt,
    // wenn nie ein Passwort festgelegt wurde.
    private String statusText(Mitarbeiter mitarbeiter) {
        LocalDate austritt = mitarbeiter.getAustrittsdatum();
        if (austritt != null) {
            return austritt.isAfter(LocalDate.now())
                    ? "Austritt am " + austritt.format(DATUMSFORMAT)
                    : "Ausgeschieden";
        }
        if (mitarbeiter.getPasswort() == null) {
            return "Einladung offen";
        }
        return mitarbeiter.isAktiv() ? "Aktiv" : "Gesperrt";
    }

    // Kleines Fenster zur Auswahl der neuen Rolle (UC30).
    private void zeigeRollenDialog(Mitarbeiter mitarbeiter) {
        Dialog fenster = new Dialog();
        fenster.setHeaderTitle("Rolle von " + mitarbeiter.getVollerName());

        Select<Rolle> auswahl = new Select<>();
        auswahl.setLabel("Rolle");
        auswahl.setItems(Rolle.values());
        auswahl.setItemLabelGenerator(Rolle::getBezeichnung);
        // Vorausgewählt ist die bisherige Rolle.
        auswahl.setValue(mitarbeiter.getRolle());
        // Zeigt die Rechte der gewählten Rolle und ändert sich mit der Auswahl.
        Paragraph rechte = new Paragraph(rechteText(mitarbeiter.getRolle()));
        auswahl.addValueChangeListener(aenderung ->
                rechte.setText(rechteText(aenderung.getValue())));

        fenster.add(new VerticalLayout(auswahl, rechte));
        fenster.setWidth("450px");

        Button abbrechen = new Button("Abbrechen", klick -> fenster.close());
        Button bestaetigen = new Button("Bestätigen", klick -> {
            rolleSpeichern(mitarbeiter, auswahl.getValue());
            fenster.close();
        });
        bestaetigen.addThemeVariants(ButtonVariant.PRIMARY);
        fenster.getFooter().add(abbrechen, bestaetigen);

        fenster.open();
    }

    // Beschreibt, was eine Rolle darf (UC30, Schritt 4).
    // Muss angepasst werden, wenn sich @RolesAllowed an den Seiten ändert.
    private String rechteText(Rolle rolle) {
        String basis = "Check-in, Check-out, Verfügbarkeit prüfen, Buchungen erfassen, ändern und stornieren, "
                + "Belegungsübersicht, Gäste anlegen und bearbeiten, Aufenthaltshistorie, Zimmerstatus";
        if (rolle == Rolle.HOTELLEITUNG) {
            return "Rechte: " + basis + ", Zimmerverwaltung, Preise, Kosten, Mitarbeiter & Rollen, Statistik & Export";
        }
        return "Rechte: " + basis;
    }

    // Die Regeln prüft der Service. Die Seite zeigt nur das Ergebnis.
    private void rolleSpeichern(Mitarbeiter mitarbeiter, Rolle neueRolle) {
        try {
            mitarbeiterService.rolleAendern(mitarbeiter.getPersonalNr(), neueRolle);
        } catch (IllegalArgumentException | IllegalStateException fehler) {
            zeigeFehler(fehler.getMessage());
            return;
        }
        Notification.show("Rolle gespeichert. Sie gilt ab der nächsten Anmeldung.")
                .addThemeVariants(NotificationVariant.SUCCESS);
        tabelleAktualisieren();
    }

    // Rote Meldung in der Bildschirmmitte, 5 Sekunden lang.
    private void zeigeFehler(String text) {
        Notification.show(text, 5000, Notification.Position.MIDDLE)
                .addThemeVariants(NotificationVariant.ERROR);
    }

    // Lädt die Liste neu und zeigt nur die Treffer zum Suchbegriff.
    private void tabelleAktualisieren() {
        String begriff = suche.getValue().trim().toLowerCase();
        tabelle.setItems(mitarbeiterService.alleMitarbeiter().stream()
                .filter(m -> (m.getVollerName() + " " + m.getEmail()).toLowerCase().contains(begriff))
                .toList());
    }
}