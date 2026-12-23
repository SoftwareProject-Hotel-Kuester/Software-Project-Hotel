// Ben und Leonard
package com.hsbi.hotelverwaltung.gast.ui;

import com.hsbi.hotelverwaltung.domain.Adresse;
import com.hsbi.hotelverwaltung.domain.Gast;
import com.hsbi.hotelverwaltung.gast.GastDaten;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.HasValue;
import com.vaadin.flow.component.card.Card;
import com.vaadin.flow.component.datepicker.DatePicker;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.EmailField;
import com.vaadin.flow.component.textfield.TextArea;
import com.vaadin.flow.component.textfield.TextField;

import java.time.LocalDate;
import java.util.List;
import java.util.Locale;

// Die Eingabefelder eines Gästeprofils als eigener Baustein.
// Gehört zu UC11 LegeGastprofilAn und UC12 BearbeiteGastprofil.
//
// Warum eine eigene Klasse? Anlegen und Bearbeiten haben dieselben 11 Felder.
// So stehen sie nur an EINER Stelle, und beide Masken sehen gleich aus.
//
// extends FormLayout: Vaadin-Formular, das die Felder in zwei Spalten anordnet
// und auf schmalen Bildschirmen automatisch untereinander stellt.
public class GastFormular extends FormLayout {

    // ---------- Eingabefelder ----------
    private final TextField vorname = new TextField("Vorname");
    private final TextField nachname = new TextField("Nachname");
    private final DatePicker geburtsdatum = new DatePicker("Geburtsdatum");
    private final EmailField email = new EmailField("E-Mail-Adresse");
    private final TextField telefon = new TextField("Telefon");
    private final TextField strasse = new TextField("Straße");
    private final TextField hausnummer = new TextField("Hausnummer");
    private final TextField plz = new TextField("PLZ");
    private final TextField ort = new TextField("Ort");
    private final TextField land = new TextField("Land");
    private final TextArea praeferenzen = new TextArea("Präferenzen");

    // Konstruktor: stellt die Felder ein und ordnet sie an.
    // Bekommt nichts. Gibt nichts zurück.
    public GastFormular() {
        felderEinrichten();

        add(vorname, nachname,
                geburtsdatum, email,
                telefon, land,
                strasse, hausnummer,
                plz, ort,
                praeferenzen);
        // Präferenzen bekommen die volle Breite (zwei Spalten).
        setColspan(praeferenzen, 2);
    }

    // Ordnet dieselben Felder in vier Abschnitten an, jeweils als helle Karte mit kleiner
    // goldener Überschrift (Design "Schlosspark", DESIGN.md):
    //   PERSON    Vorname | Nachname | Geburtsdatum
    //   KONTAKT   E-Mail | Telefon
    //   ANSCHRIFT Straße (breit) | Hausnummer (schmal)
    //             PLZ (schmal) | Ort (breit) | Land
    //   WÜNSCHE   Präferenzen
    // Wird von "Gästeprofil anlegen" (UC11) und "Gast bearbeiten" (UC12) benutzt.
    // Das Gästeportal (UC17, UC21) nutzt weiterhin die einfache Form mit zwei Spalten.
    // Wichtig: Nur EINMAL aufrufen und das Ergebnis statt des Formulars auf die Seite legen,
    // denn jedes Feld kann nur an einer Stelle stehen.
    // Bekommt nichts. Gibt zurück: die Abschnitte untereinander.
    public VerticalLayout inAbschnitten() {
        // Symbole vorne im Feld, damit man E-Mail, Telefon und Straße schneller findet.
        email.setPrefixComponent(VaadinIcon.ENVELOPE.create());
        telefon.setPrefixComponent(VaadinIcon.PHONE.create());
        strasse.setPrefixComponent(VaadinIcon.HOME.create());

        FormLayout person = spalten(3);
        person.add(vorname, nachname, geburtsdatum);

        FormLayout kontakt = spalten(2);
        kontakt.add(email, telefon);

        // Vier Spalten: Straße 3 + Hausnummer 1, dann PLZ 1 + Ort 2 + Land 1.
        FormLayout anschrift = spalten(4);
        anschrift.add(strasse, hausnummer, plz, ort, land);
        anschrift.setColspan(strasse, 3);
        anschrift.setColspan(ort, 2);

        FormLayout wuensche = spalten(1);
        wuensche.add(praeferenzen);

        VerticalLayout abschnitte = new VerticalLayout(
                abschnitt("Person", person),
                abschnitt("Kontakt", kontakt),
                abschnitt("Anschrift", anschrift),
                abschnitt("Wünsche", wuensche));
        abschnitte.setPadding(false);
        return abschnitte;
    }

    // Formular mit fester Spaltenzahl. Auf schmalen Bildschirmen (unter 600 px) alles untereinander.
    private FormLayout spalten(int anzahl) {
        FormLayout formular = new FormLayout();
        formular.setResponsiveSteps(
                new FormLayout.ResponsiveStep("0", 1),
                new FormLayout.ResponsiveStep("600px", anzahl));
        return formular;
    }

    // Ein Abschnitt: helle Karte (Card + Aura-Klasse) mit kleiner goldener Überschrift (Klasse "eyebrow").
    private Card abschnitt(String titel, Component inhalt) {
        Card karte = Anzeigebausteine.helleKarte(Anzeigebausteine.abschnittstitel(titel), inhalt);
        karte.setWidthFull();
        return karte;
    }

    // Liest alle Felder aus und packt sie in ein GastDaten-Objekt.
    // Bekommt nichts. Gibt zurück: die Eingaben.
    public GastDaten leseEingaben() {
        return new GastDaten(
                vorname.getValue(),
                nachname.getValue(),
                geburtsdatum.getValue(),   // null, wenn kein Datum gewählt wurde
                email.getValue(),
                telefon.getValue(),
                strasse.getValue(),
                hausnummer.getValue(),
                plz.getValue(),
                ort.getValue(),
                land.getValue(),
                praeferenzen.getValue());
    }

    // Füllt die Felder mit den gespeicherten Daten eines Gastes (UC12, Schritt 4).
    // Bekommt: den Gast. Gibt nichts zurück.
    public void fuelleMit(Gast gast) {
        vorname.setValue(textOderLeer(gast.getVorname()));
        nachname.setValue(textOderLeer(gast.getNachname()));
        geburtsdatum.setValue(gast.getGeburtsdatum());
        email.setValue(textOderLeer(gast.getEmail()));
        telefon.setValue(textOderLeer(gast.getTelefon()));
        praeferenzen.setValue(textOderLeer(gast.getPraeferenzen()));

        // Die Adresse ist ein eigenes Objekt. Hat der Gast keine, bleiben die Felder leer.
        Adresse adresse = gast.getAdresse();
        if (adresse == null) {
            List.of(strasse, hausnummer, plz, ort, land).forEach(TextField::clear);
        } else {
            // Land vor der PLZ setzen: Vom Land hängt ab, welche Zeichen das PLZ-Feld erlaubt.
            land.setValue(textOderLeer(adresse.getLand()));
            strasse.setValue(textOderLeer(adresse.getStrasse()));
            hausnummer.setValue(textOderLeer(adresse.getHausnummer()));
            plz.setValue(textOderLeer(adresse.getPlz()));
            ort.setValue(textOderLeer(adresse.getOrt()));
        }
    }

    // Leert alle Felder, z. B. nach dem erfolgreichen Anlegen.
    // Bekommt nichts. Gibt nichts zurück.
    public void leeren() {
        alleFelder().forEach(HasValue::clear);
    }

    // Alle 11 Felder als Liste, damit man dieselbe Einstellung nicht 11-mal schreiben muss.
    // HasValue ist das gemeinsame Vaadin-Interface aller Eingabefelder (Wert lesen, setzen, leeren).
    private List<HasValue<?, ?>> alleFelder() {
        return List.of(vorname, nachname, geburtsdatum, email, telefon, strasse, hausnummer, plz, ort, land, praeferenzen);
    }

    // UC21: Im Gästeportal darf der Gast Name und Geburtsdatum nicht selbst ändern.
    // Die Felder werden dann schreibgeschützt angezeigt. Ändern kann sie nur ein Mitarbeiter (UC12).
    // Bekommt nichts. Gibt nichts zurück.
    public void stammdatenSchreibschutz() {
        vorname.setReadOnly(true);
        nachname.setReadOnly(true);
        geburtsdatum.setReadOnly(true);
    }

    // Gibt den aktuellen Text im E-Mail-Feld zurück (z. B. für den Hinweis in UC12).
    // Bekommt nichts. Gibt zurück: den eingegebenen Text.
    public String getEmail() {
        return email.getValue();
    }

    // Meldet jede Änderung im E-Mail-Feld an die View (UC12: Hinweis bei Gästen mit Konto).
    // Bekommt: was bei einer Änderung passieren soll. Gibt nichts zurück.
    public void beiEmailAenderung(Runnable aktion) {
        email.addValueChangeListener(event -> aktion.run());
    }

    // Stellt die Felder ein: Pflichtfelder markieren, Hilfetexte, Datumsformat.
    // Bekommt nichts. Gibt nichts zurück.
    private void felderEinrichten() {
        // Vaadin soll die Felder NICHT selbst prüfen und rot färben (z. B. beim Leeren nach dem Speichern).
        // Alle Regeln prüft der GastService, Fehler zeigen wir nur als Meldung an.
        vorname.setManualValidation(true);
        nachname.setManualValidation(true);
        geburtsdatum.setManualValidation(true);
        email.setManualValidation(true);
        telefon.setManualValidation(true);
        strasse.setManualValidation(true);
        hausnummer.setManualValidation(true);
        plz.setManualValidation(true);
        ort.setManualValidation(true);
        land.setManualValidation(true);
        praeferenzen.setManualValidation(true);

        // Sternchen (*) an den Pflichtfeldern. Nur ein Hinweis, geprüft wird im Service.
        List.<HasValue<?, ?>>of(vorname, nachname, geburtsdatum, email, strasse, hausnummer, plz, ort)
                .forEach(feld -> feld.setRequiredIndicatorVisible(true));

        // Deutsches Datumsformat (TT.MM.JJJJ) und kein Datum in der Zukunft auswählbar.
        geburtsdatum.setLocale(Locale.GERMANY);
        geburtsdatum.setMax(LocalDate.now());

        // Hilfetexte in grau im Feld.
        email.setPlaceholder("z. B. max@beispiel.de");
        telefon.setPlaceholder("z. B. 0521 123456");
        hausnummer.setPlaceholder("z. B. 12a");
        plz.setPlaceholder("z. B. 33602");
        land.setPlaceholder("Deutschland");
        praeferenzen.setPlaceholder("z. B. ruhiges Zimmer, hohe Etage");

        // Schon beim Tippen nur passende Zeichen zulassen. Die eigentliche Prüfung
        // macht trotzdem der GastService, denn die Oberfläche allein kann man umgehen.
        // setAllowedCharPattern: Welche Zeichen man in das Feld überhaupt tippen kann.
        // [^0-9] heißt: alles außer Ziffern.
        vorname.setAllowedCharPattern("[^0-9]");
        nachname.setAllowedCharPattern("[^0-9]");
        ort.setAllowedCharPattern("[^0-9]");
        land.setAllowedCharPattern("[^0-9]");
        telefon.setAllowedCharPattern("[0-9+ /()-]");
        hausnummer.setAllowedCharPattern("[0-9a-zA-Z /-]");

        // Höchstlängen, damit niemand ganze Romane eintippt.
        vorname.setMaxLength(50);
        nachname.setMaxLength(50);
        telefon.setMaxLength(20);
        strasse.setMaxLength(100);
        hausnummer.setMaxLength(10);
        ort.setMaxLength(60);
        land.setMaxLength(50);
        praeferenzen.setMaxLength(255);

        // Die PLZ hängt vom Land ab. Ändert sich das Land, passen wir das PLZ-Feld an.
        plzFuerLandEinstellen();
        land.addValueChangeListener(event -> plzFuerLandEinstellen());
    }

    // PLZ in Deutschland (Land leer oder "Deutschland"): nur Ziffern, höchstens 5.
    // Im Ausland auch Buchstaben, z. B. "1012 AB" in den Niederlanden.
    // Bekommt nichts. Gibt nichts zurück.
    private void plzFuerLandEinstellen() {
        String eingabe = land.getValue();
        boolean deutschland = eingabe == null || eingabe.isBlank() || eingabe.trim().equalsIgnoreCase("Deutschland");
        if (deutschland) {
            plz.setAllowedCharPattern("[0-9]");
            plz.setMaxLength(5);
        } else {
            plz.setAllowedCharPattern("[0-9a-zA-Z -]");
            plz.setMaxLength(10);
        }
    }

    // Vaadin-Textfelder dürfen nicht auf null gesetzt werden. Aus null wird deshalb "".
    // Bekommt: den Text oder null. Gibt zurück: den Text oder "".
    private String textOderLeer(String text) {
        return text == null ? "" : text;
    }
}
