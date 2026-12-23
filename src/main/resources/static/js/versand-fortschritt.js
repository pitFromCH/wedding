/*
 * Versandfortschritt: laedt alle 5 s das JSON und setzt die fertigen Texte ein, bis der Lauf fertig ist.
 * Daten kommen ueber data-* vom Server (kein Inline-Script). Der Countdown laeuft jede Sekunde lokal weiter
 * und steht ausserhalb der Live-Region; diese aendert sich nur mit dem Fortschritt. Fuehrt die Abfrage zum
 * Login (Session abgelaufen) oder ist sie verboten, laedt die Seite neu. Ohne JavaScript zeigt die Seite
 * den Stand beim Laden.
 *
 * Fehlerliste: Eintraege haengen an der Auftrags-ID. Nur neue und geaenderte (data-stand) werden aus dem
 * template-Element gebaut, die uebrigen bleiben unberuehrt; so geht der Tastaturfokus nicht verloren. Texte kommen
 * nur ueber textContent in die Seite.
 */
(function () {
  "use strict";

  var INTERVALL = 5000;

  var karte = document.getElementById("versand-fortschritt");
  if (!karte || karte.dataset.laeuft !== "true") {
    return;
  }
  var daten = karte.dataset;
  var kacheln = karte.querySelectorAll(".admin-etappe");
  var felder = {};
  document.querySelectorAll("#versand-fortschritt [data-feld], #versand-fehler [data-feld]").forEach(function (feld) {
    felder[feld.dataset.feld] = feld;
  });

  var standZeile = document.getElementById("versand-stand");
  var fehlerKarte = document.getElementById("versand-fehler");
  var fehlerListe = document.getElementById("versand-fehler-liste");
  var vorlage = document.getElementById("versand-fehler-vorlage");

  /* Ende der Pause auf der Uhr dieser Seite, null ausserhalb der Pause. */
  var pauseBis = null;
  var ticker = null;

  /* Nur bei Aenderung schreiben: Screenreader sagen die Live-Region sonst bei jeder Abfrage an. */
  function setzeText(element, text) {
    if (element.textContent !== text) {
      element.textContent = text;
    }
  }

  function zeigePause() {
    if (pauseBis === null) {
      setzeText(felder.pause, "");
      return;
    }
    var rest = Math.max(0, Math.ceil((pauseBis - Date.now()) / 1000));
    var sekunden = rest % 60;
    var zeit = Math.floor(rest / 60) + ":" + (sekunden < 10 ? "0" : "") + sekunden;
    setzeText(felder.pause, rest === 0 ? daten.textGleich : daten.textNaechste.replace("{zeit}", zeit));
  }

  function setzePause(restSekunden) {
    pauseBis = restSekunden === null ? null : Date.now() + restSekunden * 1000;
    zeigePause();
  }

  function teil(element, name) {
    return element.querySelector('[data-teil="' + name + '"]');
  }

  /* Setzt die echte ID an die Stelle der 0 in der Adresse aus der Vorlage. */
  function setzeAdresse(element, attribut, ende, id) {
    element.setAttribute(attribut, element.getAttribute(attribut).replace("/0" + ende, "/" + id + ende));
  }

  function baueEintrag(fehler) {
    var eintrag = vorlage.content.firstElementChild.cloneNode(true);
    eintrag.dataset.auftrag = fehler.id;
    eintrag.dataset.stand = fehler.stand;
    var gastId = "fehler-" + fehler.id;
    eintrag.firstElementChild.id = gastId;
    ["name", "email", "grund"].forEach(function (name) {
      teil(eintrag, name).textContent = fehler[name];
    });
    if (fehler.haushaltId === null) {
      teil(eintrag, "aktionen").remove();
      return eintrag;
    }
    teil(eintrag, "korrigieren").setAttribute("aria-describedby", gastId);
    setzeAdresse(teil(eintrag, "korrigieren"), "href", "?", fehler.haushaltId);
    if (fehler.erneut) {
      teil(eintrag, "senden").setAttribute("aria-describedby", gastId);
      setzeAdresse(teil(eintrag, "erneut"), "action", "/erneut-senden", fehler.id);
    } else {
      teil(eintrag, "erneut").remove();
    }
    return eintrag;
  }

  /* Ersetzt einen geaenderten Eintrag; der Fokus bleibt auf demselben Knopf, sonst auf dem Titel der Liste. */
  function ersetze(alt, neu) {
    var fokus = alt.contains(document.activeElement) ? document.activeElement.dataset.teil : null;
    alt.replaceWith(neu);
    if (fokus !== null) {
      (teil(neu, fokus) || felder.fehlerTitel).focus();
    }
  }

  function zeigeFehler(stand) {
    var bisher = {};
    var fokusWeg = false;
    var ids = stand.fehlerliste.map(function (fehler) { return String(fehler.id); });
    Array.from(fehlerListe.children).forEach(function (eintrag) {
      if (ids.indexOf(eintrag.dataset.auftrag) >= 0) {
        bisher[eintrag.dataset.auftrag] = eintrag;
      } else {
        /* Inzwischen erneut gesendet (z. B. in einem anderen Tab). */
        fokusWeg = fokusWeg || eintrag.contains(document.activeElement);
        eintrag.remove();
      }
    });
    /* Beide Seiten sind nach Auftrag sortiert: bestehende Eintraege muessen nie verschoben werden. */
    stand.fehlerliste.forEach(function (fehler, i) {
      var alt = bisher[fehler.id];
      if (!alt) {
        fehlerListe.insertBefore(baueEintrag(fehler), fehlerListe.children[i] || null);
      } else if (alt.dataset.stand !== fehler.stand) {
        ersetze(alt, baueEintrag(fehler));
      }
    });
    setzeText(felder.fehlerTitel, stand.fehlerTitel);
    fehlerKarte.hidden = ids.length === 0;
    if (fokusWeg) {
      (ids.length === 0 ? standZeile : felder.fehlerTitel).focus();
    }
  }

  function zeigeAktionen(stand) {
    var fokusWeg = !stand.abbrechbar && document.activeElement === felder.abbrechen;
    setzeText(felder.offene, stand.offene);
    felder.offene.hidden = stand.offene === "";
    felder.abbrechen.hidden = !stand.abbrechbar;
    if (fokusWeg) {
      standZeile.focus();
    }
  }

  function zeige(stand) {
    ["etappe", "haupt", "fehler", "status", "ansage"].forEach(function (name) {
      setzeText(felder[name], stand[name]);
    });
    felder.balken.max = stand.anzahl;
    felder.balken.value = stand.verarbeitet;
    felder.hinweis.hidden = !stand.laeuft;
    stand.kacheln.forEach(function (kachel, i) {
      kacheln[i].className = "admin-etappe admin-etappe--" + kachel.zustand;
      setzeText(kacheln[i].lastElementChild, kachel.text);
    });
    setzePause(stand.restSekunden);
    zeigeFehler(stand);
    zeigeAktionen(stand);
  }

  function frage() {
    fetch(daten.url, {
      credentials: "same-origin",
      cache: "no-store",
      redirect: "manual",
      /* X-Requested-With: Spring Security merkt sich die Abfrage nicht als Ziel nach dem Login. */
      headers: { Accept: "application/json", "X-Requested-With": "XMLHttpRequest" }
    }).then(function (antwort) {
      if (antwort.type === "opaqueredirect" || antwort.status === 401 || antwort.status === 403) {
        window.location.reload();
        return null;
      }
      if (!antwort.ok) {
        throw new Error("Status " + antwort.status);
      }
      return antwort.json();
    }).then(function (stand) {
      if (stand === null) {
        return;
      }
      if (String(stand.laufId) !== daten.lauf) {
        /* Inzwischen laeuft ein anderer Lauf (z. B. nach dem Ruhezustand des Computers). */
        window.location.reload();
        return;
      }
      zeige(stand);
      if (stand.laeuft) {
        window.setTimeout(frage, INTERVALL);
      } else {
        window.clearInterval(ticker);
      }
    }).catch(function () {
      /* Netz weg oder App startet neu: weiter versuchen. */
      window.setTimeout(frage, INTERVALL);
    });
  }

  setzePause(daten.rest ? Number(daten.rest) : null);
  ticker = window.setInterval(zeigePause, 1000);
  window.setTimeout(frage, INTERVALL);
})();
