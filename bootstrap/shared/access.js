/* =====================================================================
   Wedding access — guest login by personal link (?g=CODE) or code entry.
   Pure helpers: Wedding.normalizeCode, Wedding.findGuest, Wedding.filterAccess
   Auto-init only on pages with <body data-wedding="…">.
   NOTE (prototype): the guest list lives in client JS and is readable.
   ===================================================================== */
(function () {
  'use strict';

  var W = window.Wedding = window.Wedding || {};
  var CODE_KEY = 'wedding:code';
  var queue = [];

  /* ------------------------------------------------------- pure helpers */
  W.normalizeCode = function (code) {
    return String(code == null ? '' : code).replace(/\s+/g, '').toUpperCase();
  };

  W.findGuest = function (code, guests) {
    var c = W.normalizeCode(code);
    if (!c) return null;
    guests = guests || (window.WeddingContent && window.WeddingContent.guests) || [];
    for (var i = 0; i < guests.length; i++) {
      if (W.normalizeCode(guests[i].code) === c) return guests[i];
    }
    return null;
  };

  /* Removes (not hides) every [data-access] element whose tokens share
     nothing with `sections`. Returns the number of removed elements. */
  W.filterAccess = function (root, sections) {
    sections = sections || [];
    var removed = 0;
    var list = Array.prototype.slice.call(root.querySelectorAll('[data-access]'));
    list.forEach(function (el) {
      if (!el.parentNode) return;
      var need = (el.getAttribute('data-access') || '').split(/\s+/).filter(Boolean);
      var ok = need.some(function (s) { return sections.indexOf(s) >= 0; });
      if (!ok) { el.parentNode.removeChild(el); removed++; }
    });
    return removed;
  };

  W.hasAccess = function (section) {
    return !!(W.guest && W.guest.sections.indexOf(section) >= 0);
  };

  /* ------------------------------------------------------------ ready */
  W.ready = false;
  W.onReady = function (fn) {
    if (W.ready) { fn(W.guest); return; }
    queue.push(fn);
  };
  function markReady() {
    W.ready = true;
    var ev;
    try { ev = new CustomEvent('wedding:ready', { detail: { guest: W.guest } }); }
    catch (e) { ev = document.createEvent('CustomEvent'); ev.initCustomEvent('wedding:ready', false, false, { guest: W.guest }); }
    document.dispatchEvent(ev);
    var q = queue; queue = [];
    q.forEach(function (fn) {
      try { fn(W.guest); } catch (err) { if (window.console) console.error(err); }
    });
  }

  W.logout = function () {
    W.store.remove(CODE_KEY);
    if (/[?&]g=/.test(location.search)) location.replace(location.href.split('?')[0]);
    else location.reload();
  };

  /* ------------------------------------------------------------- UI */
  function renderGreeting() {
    if (!W.guest) return;
    var list = document.querySelectorAll('[data-greeting]');
    for (var i = 0; i < list.length; i++) list[i].textContent = W.pick(W.guest.greeting);
  }

  function buildLogin(errorKey) {
    var box = document.createElement('div');
    box.className = 'wl-login';
    box.setAttribute('role', 'dialog');
    box.setAttribute('aria-modal', 'true');
    box.setAttribute('aria-labelledby', 'wl-login-title');
    box.innerHTML =
      '<div class="wl-login__bg" aria-hidden="true"></div>' +
      '<div class="wl-login__card">' +
        '<div class="wl-lang wl-lang--login" data-lang-switch></div>' +
        '<p class="wl-login__pre" data-i18n="login.pre"></p>' +
        '<h1 class="wl-login__names" id="wl-login-title">' +
          '<span data-i18n="couple.bride"></span>' +
          '<span class="wl-login__amp" data-i18n="couple.amp"></span>' +
          '<span data-i18n="couple.groom"></span>' +
        '</h1>' +
        '<p class="wl-login__date" data-fdate="date" data-fdate-style="full"></p>' +
        '<form class="wl-login__form" novalidate>' +
          '<label class="wl-login__label" for="wl-code" data-i18n="login.label"></label>' +
          '<div class="wl-login__row">' +
            '<input id="wl-code" name="code" type="text" autocomplete="off" autocapitalize="characters" spellcheck="false" dir="ltr" data-i18n-attr="placeholder:login.placeholder">' +
            '<button type="submit" class="wl-btn" data-i18n="login.submit"></button>' +
          '</div>' +
          '<p class="wl-login__error" role="alert" aria-live="assertive"></p>' +
          '<p class="wl-login__help" data-i18n="login.help"></p>' +
        '</form>' +
      '</div>';
    box.querySelector('.wl-login__bg').style.backgroundImage = 'url("' + W.img('hero-1') + '")';
    var err = box.querySelector('.wl-login__error');
    var input = box.querySelector('#wl-code');
    function setError(key) {
      if (key) { err.setAttribute('data-i18n', key); err.textContent = W.t(key); input.setAttribute('aria-invalid', 'true'); }
      else { err.removeAttribute('data-i18n'); err.textContent = ''; input.removeAttribute('aria-invalid'); }
    }
    setError(errorKey);
    box.querySelector('form').addEventListener('submit', function (e) {
      e.preventDefault();
      var code = W.normalizeCode(input.value);
      if (!code) { setError('login.empty'); input.focus(); return; }
      var guest = W.findGuest(code);
      if (!guest) { setError('login.error'); input.select(); return; }
      W.store.set(CODE_KEY, guest.code);
      enter(guest);
    });
    document.body.insertBefore(box, document.body.firstChild);
    W.translate(box);
    setTimeout(function () { try { input.focus(); } catch (e) {} }, 0);
    return box;
  }

  function enter(guest) {
    W.guest = guest;
    W.filterAccess(document.body, guest.sections);
    var login = document.querySelector('.wl-login');
    if (login) login.parentNode.removeChild(login);
    renderGreeting();
    document.documentElement.classList.add('authed');
    markReady();
  }

  function removeQueryCode() {
    try {
      var url = location.href.replace(/([?&])g=[^&#]*(&?)/, function (m, pre, amp) { return amp ? pre : ''; })
                             .replace(/\?(#|$)/, '$1');
      history.replaceState(null, '', url);
    } catch (e) { /* file:// in some browsers – ignore */ }
  }

  function init() {
    if (!document.body || !document.body.hasAttribute('data-wedding')) return;

    document.addEventListener('click', function (e) {
      var a = e.target.closest && e.target.closest('[data-logout]');
      if (!a) return;
      e.preventDefault();
      W.logout();
    });
    document.addEventListener('wedding:langchange', renderGreeting);

    var m = /[?&]g=([^&#]*)/.exec(location.search);
    if (m) {
      var raw = m[1].replace(/\+/g, ' ');
      var fromUrl;
      try { fromUrl = decodeURIComponent(raw); } catch (e) { fromUrl = raw; }
      var g = W.findGuest(fromUrl);
      removeQueryCode();
      if (g) { W.store.set(CODE_KEY, g.code); enter(g); return; }
      if (!W.normalizeCode(fromUrl)) { buildLogin(null); return; }
      buildLogin('login.error');
      var inp = document.getElementById('wl-code');
      if (inp) inp.value = W.normalizeCode(fromUrl);
      return;
    }
    var stored = W.store.get(CODE_KEY);
    var sg = stored && W.findGuest(stored);
    if (sg) { enter(sg); return; }
    if (stored) W.store.remove(CODE_KEY);
    buildLogin(null);
  }

  if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', init);
  else init();
})();
