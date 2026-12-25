/*
 * Gaeste-Navigation: Das mobile Menue (Bootstrap Collapse) schliesst nach dem Tippen auf einen
 * Bereich, mit Escape und beim Tippen ausserhalb. Den Sprung zur Sektion macht der Browser (Anker).
 * Beim Scrollen traegt der Punkt der aktuellen Sektion aria-current.
 * Ohne JavaScript laesst sich das Menue unter 1200 px nicht oeffnen, und es gibt keine Markierung.
 */
(function () {
  "use strict";

  var menue = document.getElementById("gast-menue");
  var knopf = document.querySelector('[data-bs-target="#gast-menue"]');
  if (!menue || !knopf) {
    return;
  }

  function verberge() {
    var collapse = window.bootstrap.Collapse.getInstance(menue);
    if (collapse) {
      collapse.hide();
    }
  }

  function istOffen() {
    return knopf.getAttribute("aria-expanded") === "true";
  }

  function schliesse() {
    if (menue.classList.contains("collapsing")) {
      /* Noch am Aufklappen: hide() waere wirkungslos, darum danach schliessen. */
      menue.addEventListener("shown.bs.collapse", verberge, { once: true });
    } else {
      verberge();
    }
  }

  menue.addEventListener("click", function (ereignis) {
    if (istOffen() && ereignis.target.closest('a[href^="#"]')) {
      schliesse();
    }
  });

  document.addEventListener("keydown", function (ereignis) {
    if (ereignis.key === "Escape" && istOffen()) {
      schliesse();
      knopf.focus();
    }
  });

  /* pointerup statt click: iOS meldet click auf nicht klickbarem Inhalt nicht; Scrollen loest es nicht aus. */
  document.addEventListener("pointerup", function (ereignis) {
    if (istOffen() && !menue.contains(ereignis.target) && !knopf.contains(ereignis.target)) {
      schliesse();
    }
  });

  /* ---------- Markierung der aktuellen Sektion ---------- */

  /* So weit unter der Navigation (px) gilt eine Sektion als erreicht; kleiner als die kuerzeste Sektion. */
  var VORLAUF = 80;

  var leiste = document.querySelector(".gast-navigation");
  var punkte = [];
  menue.querySelectorAll('a[href^="#"]').forEach(function (link) {
    var sektion = document.getElementById(link.getAttribute("href").slice(1));
    if (sektion) {
      punkte.push({ link: link, sektion: sektion });
    }
  });
  if (!punkte.length) {
    return;
  }

  /* Index des letzten Sprungziels, -1 ohne: Am Seitenende erreichen kurze Sektionen den oberen Rand nie.
     Kommt der Sprung vorher an, ist das Ziel erledigt. */
  var ziel = -1;
  var warAmEnde = false;

  function indexVon(anker) {
    return punkte.findIndex(function (punkt) {
      return punkt.link.getAttribute("href") === anker;
    });
  }

  function markiere() {
    var unterkante = leiste.getBoundingClientRect().bottom;
    var grenze = unterkante + VORLAUF;
    var aktiv = -1;
    punkte.forEach(function (punkt, i) {
      if (punkt.sektion.getBoundingClientRect().top <= grenze) {
        aktiv = i;
      }
    });

    var amEnde = window.scrollY + window.innerHeight >= document.documentElement.scrollHeight - 2;
    if (amEnde) {
      /* Ganz unten gilt das angetippte Ziel, sonst die letzte Sektion. */
      aktiv = ziel >= 0 && ziel >= aktiv ? ziel : punkte.length - 1;
    } else if (warAmEnde || (ziel >= 0 && punkte[ziel].sektion.getBoundingClientRect().top <= unterkante + 2)) {
      ziel = -1;
    }
    warAmEnde = amEnde;

    punkte.forEach(function (punkt, i) {
      if (i === aktiv) {
        punkt.link.setAttribute("aria-current", "location");
      } else {
        punkt.link.removeAttribute("aria-current");
      }
    });
  }

  function springe(anker) {
    ziel = indexVon(anker);
    warAmEnde = false;
    markiere();
  }

  /* Alle Anker der Seite, auch "Jetzt antworten": Steht das Ziel schon in der Adresse, kommt kein hashchange. */
  document.addEventListener("click", function (ereignis) {
    var link = ereignis.target.closest('a[href^="#"]');
    if (link) {
      springe(link.getAttribute("href"));
    }
  });
  window.addEventListener("hashchange", function () {
    springe(window.location.hash);
  });
  window.addEventListener("scroll", markiere, { passive: true });
  window.addEventListener("resize", markiere);
  window.addEventListener("load", markiere);
  springe(window.location.hash);
})();
