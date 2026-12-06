/* =====================================================================
   wedding3 — scrollytelling behaviour
   Runs via Wedding.onReady() after login + section filter (shared/*.js).
   1. number the chapters the guest actually sees (001 … 00n, no gaps)
   2. build the overlay menu, countdown, counters, progress/active chapter
   3. GSAP + ScrollTrigger effects – only when GSAP loaded and the user
      has no reduced-motion preference (progressive enhancement).
   Animations use only y / opacity / scale / symmetric clip-path, so RTL
   needs no mirroring logic.
   ===================================================================== */
(function () {
  'use strict';

  var W = window.Wedding;
  if (!W || !W.onReady) return;

  var html = document.documentElement;
  var DAY = 86400000;
  var chapters = [];
  var menuLinks = [];

  function $$(sel, root) {
    return Array.prototype.slice.call((root || document).querySelectorAll(sel));
  }
  function pad(n, len) {
    var s = String(Math.max(0, Math.round(n)));
    while (s.length < (len || 1)) s = '0' + s;
    return s;
  }

  /* ---- 1. Chapter numbers (after the access filter) ------------------- */
  function numberChapters() {
    chapters = $$('[data-chapter]');
    chapters.forEach(function (ch, i) {
      var n = pad(i + 1, 3);
      $$('[data-ch-num]', ch).forEach(function (el) { el.textContent = n; });
    });
    var total = pad(chapters.length, 3);
    $$('[data-ch-total]').forEach(function (el) { el.textContent = total; });
  }

  /* ---- 2a. Overlay menu ------------------------------------------------ */
  function initMenu() {
    var btn = document.getElementById('w3MenuBtn');
    var menu = document.getElementById('w3Menu');
    var list = document.getElementById('w3MenuList');
    if (!btn || !menu || !list) return;

    list.innerHTML = '';
    menuLinks = chapters.map(function (ch, i) {
      var li = document.createElement('li');
      var a = document.createElement('a');
      a.className = 'w3-menu__link';
      a.href = '#' + ch.id;
      var num = document.createElement('span');
      num.className = 'w3-menu__num';
      num.textContent = pad(i + 1, 3);
      var name = document.createElement('span');
      name.className = 'w3-menu__name';
      name.setAttribute('data-i18n', ch.getAttribute('data-chapter-title') || '');
      a.appendChild(num);
      a.appendChild(name);
      li.appendChild(a);
      list.appendChild(li);
      return a;
    });
    W.translate(list);

    var isOpen = false;
    function setOpen(state, restoreFocus) {
      isOpen = state;
      menu.classList.toggle('is-open', state);
      html.classList.toggle('w3-menu-open', state);
      /* modal: page behind the overlay is not reachable by Tab / AT */
      $$('#main, .w3-foot').forEach(function (el) {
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

  /* ---- 2b. Countdown (date from content.js) --------------------------- */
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
      els.h.textContent = pad(Math.floor((diff % DAY) / 3600000), 2);
      els.m.textContent = pad(Math.floor((diff % 3600000) / 60000), 2);
      els.s.textContent = pad(Math.floor((diff % 60000) / 1000), 2);
    }
    tick();
    setInterval(tick, 1000);
  }

  /* ---- 2c. Counters: end values derived from content.js ---------------- */
  function countValue(src) {
    var C = window.WeddingContent || {};
    if (src === 'days') {
      var t = new Date(C.date).getTime();
      return isNaN(t) ? 0 : Math.max(0, Math.floor((t - Date.now()) / DAY));
    }
    if (src === 'nights') {
      var f = C.ferien || {};
      var a = new Date(f.from + 'T12:00:00').getTime();
      var b = new Date(f.to + 'T12:00:00').getTime();
      return isNaN(a) || isNaN(b) ? 0 : Math.max(0, Math.round((b - a) / DAY));
    }
    var m = /^program:([\w-]+)$/.exec(src || '');
    if (m) {
      var prog = W.content('events.' + m[1] + '.program');
      return Array.isArray(prog) ? prog.length : 0;
    }
    return 0;
  }
  function showCount(el, v) {
    el.textContent = pad(v, parseInt(el.getAttribute('data-count-pad'), 10) || 1);
  }
  function initCounters() {
    $$('[data-count-from]').forEach(function (el) {
      el.setAttribute('data-count', countValue(el.getAttribute('data-count-from')));
    });
    /* end value by default – animation (if any) starts from 0 later */
    $$('[data-count]').forEach(function (el) { showCount(el, +el.getAttribute('data-count') || 0); });
  }

  /* ---- 2d. Progress bar + active chapter (works without GSAP) ---------- */
  function initProgress() {
    var current = $$('[data-ch-current]');
    var active = -1;
    var queued = false;

    function update() {
      queued = false;
      var max = Math.max(0, document.documentElement.scrollHeight - window.innerHeight);
      var y = window.pageYOffset || document.documentElement.scrollTop || 0;
      var p = max > 0 ? Math.min(1, Math.max(0, y / max)) : 0;
      html.style.setProperty('--w3-progress', p.toFixed(4));

      var line = window.innerHeight * 0.4;
      var idx = 0;
      for (var i = 0; i < chapters.length; i++) {
        if (chapters[i].getBoundingClientRect().top <= line) idx = i;
      }
      if (max > 0 && y >= max - 2) idx = chapters.length - 1;
      if (idx !== active) {
        active = idx;
        var n = pad(idx + 1, 3);
        current.forEach(function (el) { el.textContent = n; });
        menuLinks.forEach(function (a, i) {
          if (i === idx) a.setAttribute('aria-current', 'true');
          else a.removeAttribute('aria-current');
        });
      }
    }
    W.w3UpdateProgress = function () { active = -1; update(); };
    function schedule() {
      if (queued) return;
      queued = true;
      (window.requestAnimationFrame || setTimeout)(update);
    }
    window.addEventListener('scroll', schedule, { passive: true });
    window.addEventListener('resize', schedule);
    document.addEventListener('wedding:langchange', schedule);
    update();
  }

  /* ---- 3. GSAP / ScrollTrigger ----------------------------------------- */
  var refreshTimer = null;
  function scheduleRefresh() {
    if (!window.ScrollTrigger || !html.classList.contains('w3-motion')) {
      if (W.w3UpdateProgress) W.w3UpdateProgress();
      return;
    }
    clearTimeout(refreshTimer);
    refreshTimer = setTimeout(function () {
      try { window.ScrollTrigger.refresh(); } catch (e) { /* ignore */ }
      if (W.w3UpdateProgress) W.w3UpdateProgress();
    }, 120);
  }

  /* Layout changes from shared modules → recompute pin/trigger positions */
  function initRefreshHooks() {
    document.addEventListener('wedding:langchange', scheduleRefresh);
    document.addEventListener('submit', function (e) {
      if (e.target.matches && e.target.matches('.wr-form')) scheduleRefresh();
    });
    document.addEventListener('change', function (e) {
      if (e.target.closest && e.target.closest('.wr-choice')) scheduleRefresh();
    });
    document.addEventListener('click', function (e) {
      if (e.target.closest && e.target.closest('[data-gift-action]')) scheduleRefresh();
    });
    document.addEventListener('load', function (e) {
      if (e.target && e.target.tagName === 'IMG') scheduleRefresh();
    }, true);
    window.addEventListener('load', scheduleRefresh);
    if (document.fonts) {
      if (document.fonts.ready) document.fonts.ready.then(scheduleRefresh);
      /* e.g. the Arabic webfont arrives after a language switch */
      if (document.fonts.addEventListener) document.fonts.addEventListener('loadingdone', scheduleRefresh);
    }
    /* any other height change (re-rendered forms, late fonts, …) */
    if ('ResizeObserver' in window) {
      var lastH = 0;
      new ResizeObserver(function () {
        var h = document.getElementById('main') ? document.getElementById('main').offsetHeight : 0;
        if (Math.abs(h - lastH) > 1) { lastH = h; scheduleRefresh(); }
      }).observe(document.getElementById('main') || document.body);
    }
  }

  function heroMotion(gsap) {
    var hero = document.querySelector('.hero');
    if (!hero) return;
    gsap.from(hero.querySelectorAll('[data-hero-in]'), {
      opacity: 0, y: 28, duration: 1.1, ease: 'power3.out', stagger: 0.09, delay: 0.1
    });
    var st = { trigger: hero, start: 'top top', end: 'bottom top', scrub: true };
    gsap.to(hero.querySelector('.hero__bg'), { yPercent: 14, scale: 1.06, ease: 'none', scrollTrigger: st });
    gsap.to(hero.querySelector('.hero__inner'), {
      y: -60, opacity: 0.15, ease: 'none',
      scrollTrigger: { trigger: hero, start: 'top top', end: 'bottom 20%', scrub: true }
    });
    gsap.to(hero.querySelector('.scroll-hint'), {
      opacity: 0, ease: 'none',
      scrollTrigger: { trigger: hero, start: 'top top', end: '15% top', scrub: true }
    });
  }

  function storyMotion(gsap) {
    var stage = document.querySelector('[data-story]');
    if (!stage) return;
    var steps = $$('.story-step', stage);
    if (steps.length < 2) return;
    var n = steps.length;
    var media = steps.map(function (s) { return s.querySelector('.story-step__media img'); });
    var texts = steps.map(function (s) { return s.querySelector('.story-step__text'); });

    /* opacity (not autoAlpha/visibility): all steps stay reachable for
       screen readers and find-in-page; only the current one takes clicks */
    var current = -1;
    function setCurrent(idx) {
      if (idx === current) return;
      current = idx;
      steps.forEach(function (s, k) { s.style.pointerEvents = k === idx ? '' : 'none'; });
    }
    gsap.set(steps.slice(1), { opacity: 0 });
    setCurrent(0);
    var tl = gsap.timeline({
      defaults: { ease: 'none' },
      scrollTrigger: {
        trigger: stage,
        start: 'top top',
        end: '+=' + ((n - 1) * 100) + '%',   /* 4 steps → +=300% */
        pin: true,
        scrub: true,
        anticipatePin: 1,
        invalidateOnRefresh: true,
        refreshPriority: 1,   /* created after the triggers below it → refresh first */
        onUpdate: function (self) {
          stage.style.setProperty('--story-p', self.progress.toFixed(4));
          /* step i takes over at the middle of its hand-over (time i - 0.25) */
          var t = tl.time();
          var idx = 0;
          for (var k = 1; k < n; k++) if (t >= k - 0.25) idx = k;
          setCurrent(idx);
        }
      }
    });
    tl.fromTo(media[0], { scale: 1 }, { scale: 1.08, duration: n - 0.5 }, 0);
    /* images cross-fade; texts hand over one after the other (never two
       texts visible at the same time) */
    for (var i = 1; i < n; i++) {
      var at = i - 0.5;
      tl.to(texts[i - 1], { opacity: 0, y: -40, duration: 0.22 }, at)
        .to(steps[i - 1], { opacity: 0, duration: 0.5 }, at)
        .fromTo(steps[i], { opacity: 0 }, { opacity: 1, duration: 0.5, immediateRender: false }, at)
        .fromTo(media[i], { scale: 1.14 }, { scale: 1, duration: 1 }, at)
        .fromTo(texts[i], { opacity: 0, y: 40 }, { opacity: 1, y: 0, duration: 0.25 }, at + 0.25);
    }
    tl.to({}, { duration: 0.25 });
    return function () { steps.forEach(function (s) { s.style.pointerEvents = ''; }); };
  }

  function imageReveals(gsap) {
    $$('[data-reveal]').forEach(function (fig) {
      var st = { trigger: fig, start: 'top 92%', end: 'top 30%', scrub: true };
      gsap.fromTo(fig,
        { clipPath: 'inset(16% 12% 16% 12%)' },
        { clipPath: 'inset(0% 0% 0% 0%)', ease: 'none', scrollTrigger: st });
      var img = fig.querySelector('img');
      if (img) gsap.fromTo(img, { scale: 1.3 }, { scale: 1, ease: 'none', scrollTrigger: st });
    });
  }

  function counterMotion(gsap, ST) {
    $$('[data-count]').forEach(function (el) {
      var end = +el.getAttribute('data-count') || 0;
      var o = { v: 0 };
      showCount(el, 0);
      ST.create({
        trigger: el, start: 'top 92%', end: 'max', once: true,
        onEnter: function () {
          gsap.to(o, {
            v: end, duration: 1.6, ease: 'power2.out',
            onUpdate: function () { showCount(el, o.v); },
            onComplete: function () { showCount(el, end); }
          });
        }
      });
    });
  }

  function textReveals(gsap) {
    $$('.rv').forEach(function (el) {
      gsap.fromTo(el, { opacity: 0, y: 36 }, {
        opacity: 1, y: 0, duration: 0.9, ease: 'power3.out',
        scrollTrigger: { trigger: el, start: 'top 90%', end: 'max', toggleActions: 'play none none none' }
      });
    });
    $$('.ch-bignum').forEach(function (el) {
      gsap.fromTo(el, { y: 60 }, {
        y: -40, ease: 'none',
        scrollTrigger: { trigger: el.closest('.ch') || el, start: 'top bottom', end: 'bottom top', scrub: true }
      });
    });
  }

  function initMotion() {
    var gsap = window.gsap;
    var ST = window.ScrollTrigger;
    if (!gsap || !ST || typeof gsap.matchMedia !== 'function') return;   /* static page */

    try {
      gsap.registerPlugin(ST);
      ST.config({ ignoreMobileResize: true });
      var mm = gsap.matchMedia();
      var failed = function (err) {
        if (window.console) console.warn('wedding3: animations disabled', err);
        setTimeout(function () {
          try { mm.revert(); } catch (e) {}
          html.classList.remove('w3-motion', 'w3-pin');
          scheduleRefresh();
        }, 0);
      };
      /* reduced motion: nothing below runs → no pins, no scrub */
      mm.add('(prefers-reduced-motion: no-preference)', function () {
        var cleanup = function () {
          html.classList.remove('w3-motion');
          $$('[data-count]').forEach(function (el) { showCount(el, +el.getAttribute('data-count') || 0); });
        };
        try {
          html.classList.add('w3-motion');
          heroMotion(gsap);
          imageReveals(gsap);
          counterMotion(gsap, ST);
          textReveals(gsap);
        } catch (err) { failed(err); }
        return cleanup;
      });
      /* the pinned 100svh story needs a tall enough viewport (not on
         landscape phones); below that the steps stay stacked */
      mm.add('(prefers-reduced-motion: no-preference) and (min-height: 560px)', function () {
        var undo = null;
        try {
          html.classList.add('w3-pin');
          undo = storyMotion(gsap);
        } catch (err) { failed(err); }
        return function () {
          html.classList.remove('w3-pin');
          if (undo) undo();
        };
      });
      ST.refresh();
    } catch (err) {
      html.classList.remove('w3-motion', 'w3-pin');
      if (window.console) console.warn('wedding3: animations disabled', err);
    }
  }

  /* ---- Boot -------------------------------------------------------------- */
  function init() {
    numberChapters();
    initMenu();
    initCountdown();
    initCounters();
    initProgress();
    initRefreshHooks();
    /* shared modules (RSVP, wish list, galleries) render in their own
       onReady callbacks right after this one → set up motion afterwards */
    setTimeout(function () {
      initMotion();
      scheduleRefresh();
    }, 0);
  }

  W.onReady(init);
})();
