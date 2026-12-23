/*
 * Versandfortschritt: laedt alle 5 s das JSON und setzt die fertigen Texte ein, bis der Lauf fertig ist.
 * Daten kommen ueber data-* vom Server (kein Inline-Script). Der Countdown laeuft jede Sekunde lokal weiter
 * und steht ausserhalb der Live-Region; diese aendert sich nur mit dem Fortschritt. Fuehrt die Abfrage zum
 * Login (Session abgelaufen) oder ist sie verboten, laedt die Seite neu. Ohne JavaScript zeigt die Seite
 * den Stand beim Laden.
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
  karte.querySelectorAll("[data-feld]").forEach(function (feld) {
    felder[feld.dataset.feld] = feld;
  });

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
