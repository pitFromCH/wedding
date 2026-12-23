/*
 * Gaeste-Navigation: Das mobile Menue (Bootstrap Collapse) schliesst nach dem Tippen auf einen
 * Bereich, mit Escape und beim Tippen ausserhalb. Den Sprung zur Sektion macht der Browser (Anker).
 * Ohne JavaScript laesst sich das Menue unter 992 px nicht oeffnen.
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
})();
