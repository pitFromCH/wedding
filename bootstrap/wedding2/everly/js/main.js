/* =====================================================================
   Everly — template behaviour (vanilla JS, zero dependencies)
   Starts via Wedding.onReady() once the guest is logged in and the
   page has been filtered to the guest's sections.
   ===================================================================== */
(function () {
  'use strict';

  var W = window.Wedding;
  var reduceMotion = window.matchMedia('(prefers-reduced-motion: reduce)').matches;
  var MOBILE_NAV_MAX = 1199;

  /* ---- Sticky header ------------------------------------------------ */
  function initHeader() {
    var header = document.getElementById('siteHeader');
    if (!header) return;
    var onScroll = function () {
      header.classList.toggle('is-stuck', window.scrollY > 40);
    };
    onScroll();
    window.addEventListener('scroll', onScroll, { passive: true });
  }

  /* ---- Mobile navigation -------------------------------------------- */
  function initMobileNav() {
    var toggle = document.getElementById('navToggle');
    var menu = document.getElementById('navMenu');
    var backdrop = document.getElementById('navBackdrop');
    if (!toggle || !menu) return;

    var label = function (state) {
      var key = state ? 'nav.menuClose' : 'nav.menuOpen';
      toggle.setAttribute('data-i18n-attr', 'aria-label:' + key);
      toggle.setAttribute('aria-label', W.t(key));
    };
    var open = function (state) {
      menu.classList.toggle('open', state);
      toggle.setAttribute('aria-expanded', state ? 'true' : 'false');
      label(state);
      if (backdrop) {
        backdrop.hidden = false;
        backdrop.classList.toggle('show', state);
      }
      document.body.style.overflow = state ? 'hidden' : '';
    };

    toggle.addEventListener('click', function () {
      open(!menu.classList.contains('open'));
    });
    if (backdrop) backdrop.addEventListener('click', function () { open(false); });
    menu.addEventListener('click', function (e) {
      if (e.target.closest('a')) open(false);
    });
    document.addEventListener('keydown', function (e) {
      if (e.key === 'Escape' && menu.classList.contains('open')) open(false);
    });
    window.addEventListener('resize', function () {
      if (window.innerWidth > MOBILE_NAV_MAX && menu.classList.contains('open')) open(false);
    });
  }

  /* ---- Countdown (date from content.js) ----------------------------- */
  function initCountdown() {
    var box = document.getElementById('countdown');
    if (!box) return;
    var target = new Date(window.WeddingContent.date).getTime();
    if (isNaN(target)) return;

    var els = {
      days: document.getElementById('cd-days'),
      hours: document.getElementById('cd-hours'),
      mins: document.getElementById('cd-mins'),
      secs: document.getElementById('cd-secs'),
      chip: document.getElementById('chipDays')
    };
    var pad = function (n) { return (n < 10 ? '0' : '') + n; };

    var tick = function () {
      var diff = target - Date.now();
      if (diff < 0) diff = 0;
      var d = Math.floor(diff / 86400000);
      var h = Math.floor((diff % 86400000) / 3600000);
      var m = Math.floor((diff % 3600000) / 60000);
      var s = Math.floor((diff % 60000) / 1000);
      if (els.days) els.days.textContent = d;
      if (els.hours) els.hours.textContent = pad(h);
      if (els.mins) els.mins.textContent = pad(m);
      if (els.secs) els.secs.textContent = pad(s);
      if (els.chip) els.chip.textContent = d;
    };
    tick();
    setInterval(tick, 1000);
  }

  /* ---- Scroll-spy active nav link ----------------------------------- */
  function initScrollSpy() {
    var links = Array.prototype.slice.call(document.querySelectorAll('.nav-menu a[href^="#"]'));
    if (!links.length || !('IntersectionObserver' in window)) return;
    var map = {};
    var sections = [];
    links.forEach(function (link) {
      var id = link.getAttribute('href').slice(1);
      var sec = id && document.getElementById(id);
      if (sec) { map[id] = link; sections.push(sec); }
    });

    var obs = new IntersectionObserver(function (entries) {
      entries.forEach(function (entry) {
        if (entry.isIntersecting) {
          links.forEach(function (l) { l.classList.remove('active'); });
          var active = map[entry.target.id];
          if (active) active.classList.add('active');
        }
      });
    }, { rootMargin: '-45% 0px -50% 0px', threshold: 0 });

    sections.forEach(function (s) { obs.observe(s); });
  }

  /* ---- Reveal on scroll --------------------------------------------- */
  function initReveal() {
    var items = Array.prototype.slice.call(document.querySelectorAll('.reveal'));
    if (!items.length) return;
    if (reduceMotion || !('IntersectionObserver' in window)) {
      items.forEach(function (el) { el.classList.add('in'); });
      return;
    }
    var obs = new IntersectionObserver(function (entries, observer) {
      entries.forEach(function (entry) {
        if (entry.isIntersecting) {
          entry.target.classList.add('in');
          observer.unobserve(entry.target);
        }
      });
    }, { rootMargin: '0px 0px -8% 0px', threshold: 0.08 });
    items.forEach(function (el) { obs.observe(el); });
  }

  /* ---- Alternate section backgrounds over the sections this guest
          actually sees (hidden ones are removed from the DOM) ---------- */
  function initSectionStripes() {
    var secs = document.querySelectorAll('#main > section.section');
    for (var i = 0; i < secs.length; i++) secs[i].classList.toggle('section--blush', i % 2 === 1);
  }

  /* ---- Boot (after login + section filter) -------------------------- */
  function init() {
    initSectionStripes();
    initHeader();
    initMobileNav();
    initCountdown();
    initScrollSpy();
    initReveal();
  }

  W.onReady(init);
})();
