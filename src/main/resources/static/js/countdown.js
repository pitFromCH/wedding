/*
 * Countdown der Startseite. Daten kommen ueber data-* vom Server (kein Inline-Script):
 * data-ziel (nur vor dem Ziel) / data-ende (ISO mit Zuercher Offset),
 * data-text-heute / data-text-danach. Laeuft nach dem Ziel weiter und wechselt um
 * Mitternacht (data-ende) auf den Danach-Text. Ohne JavaScript bleiben Datum und
 * Platzhalter-Kacheln lesbar. Bei prefers-reduced-motion nur minuetliche Aktualisierung,
 * die Sekunden-Kachel ist dann ausgeblendet.
 */
(function () {
  "use strict";

  var element = document.getElementById("countdown");
  if (!element) {
    return;
  }
  var daten = element.dataset;
  var ziel = daten.ziel ? Date.parse(daten.ziel) : -Infinity;
  var ende = Date.parse(daten.ende);
  if (isNaN(ziel) || isNaN(ende)) {
    return;
  }
  var textHeute = daten.textHeute;
  var textDanach = daten.textDanach;
  var hinweis = element.tagName === "P" ? element : null;

  var felder = {};
  element.querySelectorAll("[data-einheit]").forEach(function (feld) {
    felder[feld.dataset.einheit] = feld;
  });

  var ruhig = window.matchMedia && window.matchMedia("(prefers-reduced-motion: reduce)").matches;
  if (ruhig && felder.sekunden) {
    felder.sekunden.closest("li").hidden = true;
  }
  var timer = null;

  function zweistellig(n) {
    return n < 10 ? "0" + n : String(n);
  }

  function zeige(text) {
    if (!hinweis) {
      hinweis = document.createElement("p");
      hinweis.className = "gast-countdown-fertig";
      element.replaceWith(hinweis);
    }
    if (hinweis.textContent !== text) {
      hinweis.textContent = text;
    }
  }

  /* false, sobald nichts mehr zu aktualisieren ist (nach dem Zieltag). */
  function tick() {
    var jetzt = Date.now();
    if (jetzt >= ende) {
      zeige(textDanach);
      return false;
    }
    if (jetzt >= ziel) {
      zeige(textHeute);
      return true;
    }
    var s = Math.floor((ziel - jetzt) / 1000);
    felder.tage.textContent = String(Math.floor(s / 86400));
    felder.stunden.textContent = zweistellig(Math.floor((s % 86400) / 3600));
    felder.minuten.textContent = zweistellig(Math.floor((s % 3600) / 60));
    felder.sekunden.textContent = zweistellig(s % 60);
    return true;
  }

  if (tick()) {
    timer = setInterval(function () {
      if (!tick()) {
        clearInterval(timer);
      }
    }, ruhig ? 60000 : 1000);
  }
})();
