/* =====================================================================
   wedding4 — "Fotoautomat & Collage" behaviour
   Runs via Wedding.onReady() after login + section filter (shared/*.js).
   1. overlay menu built from the sections the guest actually sees
   2. countdown, header state, active menu entry, contact mail link
   3. intro: the photo strip drops out of the photo-booth slot into the
      steel tray (CSS keyframes); "Einladung öffnen" scrolls to the collage
   4. collage pieces + content photos appear when scrolled into view
      (IntersectionObserver + CSS transitions, no library)
   5. record "Klick zum Hören": visual play/pause toggle; plays
      audio/song.mp3 if that file exists, otherwise stays silent
   Motion is progressive enhancement: html.w4-motion is only set when the
   user has no reduced-motion preference and IntersectionObserver exists.
   Without it everything is shown in its final place. Animations move only
   vertically / fade / scale, so RTL needs no mirroring.
   ===================================================================== */
(function () {
  'use strict';

  var W = window.Wedding;
  if (!W || !W.onReady) return;

  var html = document.documentElement;
  var DAY = 86400000;
  var SONG = 'audio/song.mp3';
  var sections = [];
  var menuLinks = [];
  var reduceMq = window.matchMedia ? window.matchMedia('(prefers-reduced-motion: reduce)') : null;

  function $$(sel, root) {
    return Array.prototype.slice.call((root || document).querySelectorAll(sel));
  }
  function pad(n, len) {
    var s = String(Math.max(0, Math.floor(n)));
    while (s.length < (len || 1)) s = '0' + s;
    return s;
  }
  function motionOn() { return html.classList.contains('w4-motion'); }

  /* ---- 1. Overlay menu ------------------------------------------------- */
  function initMenu() {
    var btn = document.getElementById('w4MenuBtn');
    var menu = document.getElementById('w4Menu');
    var list = document.getElementById('w4MenuList');
    if (!btn || !menu || !list) return;

    sections = $$('[data-nav]');
    list.innerHTML = '';
    menuLinks = sections.map(function (sec) {
      var li = document.createElement('li');
      var a = document.createElement('a');
      a.className = 'w4-menu__link';
      a.href = '#' + sec.id;
      a.setAttribute('data-i18n', sec.getAttribute('data-nav') || '');
      li.appendChild(a);
      list.appendChild(li);
      return a;
    });
    W.translate(list);

    var isOpen = false;
    function setOpen(state, restoreFocus) {
      isOpen = state;
      menu.classList.toggle('is-open', state);
      html.classList.toggle('w4-menu-open', state);
      /* modal: the page behind the overlay is not reachable by Tab / AT */
      $$('#main, .w4-foot').forEach(function (el) {
        if (state) el.setAttribute('inert', ''); else el.removeAttribute('inert');
      });
      btn.setAttribute('aria-expanded', state ? 'true' : 'false');
      var key = state ? 'nav.menuClose' : 'nav.menuOpen';
      btn.setAttribute('data-i18n-attr', 'aria-label:' + key);
      btn.setAttribute('aria-label', W.t(key));
      if (state) {
        var first = menu.querySelector('[aria-current="true"]') || menuLinks[0];
        if (first) setTimeout(function () { try { first.focus(); } catch (e) {} }, 50);
      } else if (restoreFocus) {
        try { btn.focus(); } catch (e) {}
      }
    }
    setOpen(false);

    btn.addEventListener('click', function () { setOpen(!isOpen, true); });
    menu.addEventListener('click', function (e) {
      if (e.target.closest('a')) setOpen(false, false);
    });
    document.addEventListener('keydown', function (e) {
      if (e.key === 'Escape' && isOpen) setOpen(false, true);
    });
  }

  /* ---- 2a. Countdown (date from content.js) --------------------------- */
  function initCountdown() {
    var target = new Date(window.WeddingContent.date).getTime();
    if (isNaN(target)) return;
    var els = {
      d: document.getElementById('cd-days'),
      h: document.getElementById('cd-hours'),
      m: document.getElementById('cd-mins'),
      s: document.getElementById('cd-secs')
    };
    if (!els.d) return;
    function tick() {
      var diff = Math.max(0, target - Date.now());
      els.d.textContent = Math.floor(diff / DAY);
      els.h.textContent = pad((diff % DAY) / 3600000, 2);
      els.m.textContent = pad((diff % 3600000) / 60000, 2);
      els.s.textContent = pad((diff % 60000) / 1000, 2);
    }
    tick();
    setInterval(tick, 1000);
  }

  /* ---- 2b. Header state + active menu entry --------------------------- */
  function initScrollState() {
    var head = document.getElementById('w4Head');
    var active = -1;
    var queued = false;
    function update() {
      queued = false;
      var y = window.pageYOffset || html.scrollTop || 0;
      if (head) head.classList.toggle('is-scrolled', y > 8);
      var line = window.innerHeight * 0.4;
      var idx = 0;
      for (var i = 0; i < sections.length; i++) {
        if (sections[i].getBoundingClientRect().top <= line) idx = i;
      }
      if (idx !== active) {
        active = idx;
        menuLinks.forEach(function (a, k) {
          if (k === idx) a.setAttribute('aria-current', 'true');
          else a.removeAttribute('aria-current');
        });
      }
    }
    function schedule() {
      if (queued) return;
      queued = true;
      (window.requestAnimationFrame || setTimeout)(update);
    }
    window.addEventListener('scroll', schedule, { passive: true });
    window.addEventListener('resize', schedule);
    update();
  }

  /* ---- 2c. Contact mail link (address from content.js) ------------------ */
  function initMail() {
    var a = document.getElementById('w4Mail');
    var to = window.WeddingContent.mail && window.WeddingContent.mail.to;
    if (a && to) a.setAttribute('href', 'mailto:' + to);
  }

  /* ---- 3. Intro: photo strip drops into the tray ------------------------ */
  function initBooth() {
    var booth = document.getElementById('booth');
    if (!booth) return;
    function drop() {
      if (!motionOn()) return;
      booth.classList.remove('is-dropping');
      void booth.offsetWidth;   /* restart the keyframes */
      booth.classList.add('is-dropping');
    }
    /* a click on the tray prints the strip again */
    booth.addEventListener('click', drop);
    setTimeout(drop, 350);
  }

  /* ---- 4. Appear on scroll ---------------------------------------------- */
  var io = null;
  function initAppear() {
    /* galleries are rendered by shared/gallery.js in its own onReady call */
    $$('.wl-gallery__item').forEach(function (a) { a.setAttribute('data-drop', ''); });
    var targets = $$('[data-drop], #collage');

    if (motionOn() && 'IntersectionObserver' in window) {
      io = new IntersectionObserver(function (entries) {
        entries.forEach(function (en) {
          if (!en.isIntersecting) return;
          var el = en.target;
          io.unobserve(el);
          /* small stagger for siblings entering together (galleries …) */
          var sibs = el.parentNode ? $$(':scope > [data-drop]', el.parentNode) : [];
          var k = Math.max(0, sibs.indexOf(el));
          setTimeout(function () { el.classList.add('is-in'); }, Math.min(k, 5) * 90);
        });
      }, { rootMargin: '0px 0px -8% 0px', threshold: 0.12 });
      targets.forEach(function (el) { io.observe(el); });
    } else {
      targets.forEach(function (el) { el.classList.add('is-in'); });
    }
  }

  /* reduced motion switched on later: show everything in its final state */
  function stopMotion() {
    html.classList.remove('w4-motion');
    if (io) { io.disconnect(); io = null; }
    $$('[data-drop], #collage').forEach(function (el) { el.classList.add('is-in'); });
  }

  /* ---- 5. Record: music toggle ------------------------------------------ */
  function initRecord() {
    var btn = document.getElementById('w4Record');
    if (!btn) return;
    var audio = null;
    var broken = false;

    function setPlaying(on) {
      btn.classList.toggle('is-playing', on);
      btn.setAttribute('aria-pressed', on ? 'true' : 'false');
      var key = on ? 'w4.pause' : 'w4.play';
      btn.setAttribute('data-i18n-attr', 'aria-label:' + key);
      btn.setAttribute('aria-label', W.t(key));
    }

    btn.addEventListener('click', function () {
      var on = !btn.classList.contains('is-playing');
      setPlaying(on);
      if (broken) return;   /* no song file: the toggle stays purely visual */
      try {
        if (!audio) {
          audio = new Audio(SONG);
          audio.loop = true;
          audio.addEventListener('error', function () { broken = true; audio = null; });
        }
        if (on) {
          var p = audio.play();
          if (p && p.catch) p.catch(function () { /* missing file / autoplay rules: stay silent */ });
        } else {
          audio.pause();
        }
      } catch (e) { broken = true; }
    });
  }

  /* ---- Boot -------------------------------------------------------------- */
  function init() {
    if (!(reduceMq && reduceMq.matches) && 'IntersectionObserver' in window) {
      html.classList.add('w4-motion');
    }
    if (reduceMq) {
      var onChange = function () { if (reduceMq.matches) stopMotion(); };
      if (reduceMq.addEventListener) reduceMq.addEventListener('change', onChange);
      else if (reduceMq.addListener) reduceMq.addListener(onChange);
    }
    initMenu();
    initCountdown();
    initScrollState();
    initMail();
    initBooth();
    initRecord();
    /* shared modules (RSVP, wish list, galleries) render in their own
       onReady callbacks right after this one → observe afterwards */
    setTimeout(initAppear, 0);
  }

  W.onReady(init);
})();
