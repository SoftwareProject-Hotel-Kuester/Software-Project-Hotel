// Leonard
package com.hsbi.hotelverwaltung.gaesteportal;

import com.hsbi.hotelverwaltung.domain.Buchung;
import com.hsbi.hotelverwaltung.domain.Buchungsstatus;
import com.hsbi.hotelverwaltung.domain.Zimmer;
import com.hsbi.hotelverwaltung.gast.ui.Anzeigebausteine;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.card.Card;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;

import java.time.LocalDate;

// Fenster mit den Details einer Buchung (UC18 Schritt 4).
// extends Dialog: ein Fenster, das sich über die Seite legt.
//
// Von hier aus kann der Gast seine Buchung ändern (UC19) oder stornieren (UC20).
class BuchungDetailsDialog extends Dialog {

    // Kontaktdaten für UC20 E1. Platzhalter, die echten Daten stimmen wir im Team ab.
    private static final String HOTEL_TELEFON = "0521 12345-0";
    private static final String HOTEL_EMAIL = "rezeption@sparrenhof.test";

    // Bekommt: die Buchung, deren Details angezeigt werden sollen,
    // und das, was beim Ändern und beim Stornieren passieren soll (kommt von MeineBuchungenView).
    BuchungDetailsDialog(Buchung buchung, Runnable beimAendern, Runnable beimStornieren) {
        setHeaderTitle("Buchung Nr. " + buchung.getBuchungsNr());

        // Die Daten stehen in zwei Spalten "Beschriftung – Wert" (Klasse "datenliste")
        // in einem Kasten (Card). Die Bausteine dafür kommen aus Anzeigebausteine,
        // so sieht es genauso aus wie bei Check-in und Check-out.
        Zimmer zimmer = buchung.getZimmer();
        Div daten = Anzeigebausteine.datenliste(
                "Zimmer", zimmer.getZimmerNr() + ", " + zimmer.getEtage() + ". Etage",
                "Klasse", zimmer.getZimmerklasse().getBezeichnung(),
                "Belegungsart", zimmer.getBelegungsart().getBezeichnung(),
                "Zeitraum", DatumUndPreisFormat.datum(buchung.getAnreise())
                        + " bis " + DatumUndPreisFormat.datum(buchung.getAbreise()),
                "Nächte", String.valueOf(buchung.anzahlNaechte()),
                "Gesamtpreis", DatumUndPreisFormat.preis(buchung.getGesamtpreis()));
        // Der Status ist kein Text, sondern ein farbiges Badge. Deshalb einzeln mit datenzeile.
        Anzeigebausteine.datenzeile(daten, "Status", MeineBuchungenView.statusBadge(buchung));
        Anzeigebausteine.datenzeile(daten, "Gebucht am", new Span(DatumUndPreisFormat.datum(buchung.getErstelltAm())));

        Card karte = new Card();
        karte.add(daten);
        add(karte);

        // UC19 und UC20: Ändern und Stornieren gehen nur, wenn die Buchung "gebucht" ist
        // und die Anreise in der Zukunft liegt. Die Regel steht in der Klasse Buchung.
        boolean darfGeaendertWerden = buchung.kannVomGastGeaendertWerden(LocalDate.now());
        boolean istEingecheckt = buchung.getStatus() == Buchungsstatus.EINGECHECKT;

        // UC19: Ändern öffnet das Fenster zum Ändern des Zeitraums.
        Button aendern = new Button("Ändern", klick -> {
            close();
            beimAendern.run();
        });
        aendern.setEnabled(darfGeaendertWerden);

        // UC20: Bei eingecheckten Buchungen ist "Stornieren" auch aktiv, zeigt aber die Hotelkontakte (E1).
        // Bei stornierten oder vergangenen Buchungen sind beide Buttons ausgegraut.

        Button stornieren = new Button("Stornieren", klick -> {
            if (istEingecheckt) {
                zeigeHotelKontakt();
            } else {
                close();
                new StornierenDialog(buchung, beimStornieren).open();
            }
        });
        stornieren.setEnabled(darfGeaendertWerden || istEingecheckt);

        Button schliessen = new Button("Schließen", klick -> close());
        getFooter().add(aendern, stornieren, schliessen);
    }

    // UC20 E1: Der Gast ist schon eingecheckt. Online stornieren geht nicht mehr,
    // deshalb zeigen wir ihm, wie er das Hotel erreicht.
    private void zeigeHotelKontakt() {
        Dialog kontakt = new Dialog();
        kontakt.setHeaderTitle("Stornieren nicht möglich");
        kontakt.add(new Paragraph("Sie sind bereits eingecheckt. Bitte wenden Sie sich direkt an die Rezeption."));
        kontakt.add(Anzeigebausteine.datenliste("Telefon", HOTEL_TELEFON, "E-Mail", HOTEL_EMAIL));
        kontakt.getFooter().add(new Button("OK", klick -> kontakt.close()));
        kontakt.open();
    }
}
