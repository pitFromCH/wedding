/* =====================================================================
   Wedding responses — RSVP per unlocked event (apero / hochzeit / ferien)
   and wish-list reservations. Stored in the guest's browser under
   "wedding:<template>:<code>:" (template from body[data-wedding]).
   Every change goes through Wedding.notify() → e-mail preview (mock).
   ===================================================================== */
(function () {
  'use strict';

  var W = window.Wedding = window.Wedding || {};
  var EVENT_IDS = ['apero', 'hochzeit', 'ferien'];
  var MAILTO_MAX = 1800;

  function C() { return window.WeddingContent || {}; }
  function esc(s) {
    return String(s == null ? '' : s).replace(/[&<>"']/g, function (c) {
      return { '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c];
    });
  }

  W.storagePrefix = function (template, code) {
    return 'wedding:' + template + ':' + code + ':';
  };
  function prefix() {
    var tpl = (document.body && document.body.getAttribute('data-wedding')) || 'default';
    return W.storagePrefix(tpl, W.guest ? W.guest.code : 'anon');
  }

  /* ------------------------------------------------------------ data */
  function eventInfo(id) {
    if (id === 'ferien') {
      var f = C().ferien || {};
      return { id: 'ferien', title: f.title, date: f.from, dateTo: f.to, time: '', place: f.resort, rawTitle: W.pick(f.title, 'de') };
    }
    var ev = W.content('events.' + id) || {};
    return { id: id, title: ev.title, date: ev.date, time: ev.time, place: ev.place, rawTitle: W.pick(ev.title, 'de') };
  }

  W.getRsvp = function (id) { return W.store.getJSON(prefix() + 'rsvp:' + id); };
  W.saveRsvp = function (id, data) {
    data.updatedAt = new Date().toISOString();
    return W.store.setJSON(prefix() + 'rsvp:' + id, data);
  };
  W.getGift = function (id) { return W.store.getJSON(prefix() + 'gift:' + id); };
  W.setGift = function (id, reserved) {
    if (reserved) return W.store.setJSON(prefix() + 'gift:' + id, { reservedAt: new Date().toISOString() });
    W.store.remove(prefix() + 'gift:' + id);
    return W.store.persistent;
  };

  /* ---------------------------------------------------------- notify */
  W.buildMailto = function (to, subject, body) {
    var head = 'mailto:' + to + '?subject=' + encodeURIComponent(subject) + '&body=';
    var b = body;
    var url = head + encodeURIComponent(b);
    while (url.length > MAILTO_MAX && b.length > 0) {
      /* one UTF-16 unit encodes to at most 9 chars → never cut more than needed */
      b = b.slice(0, Math.max(0, b.length - Math.max(1, Math.ceil((url.length - MAILTO_MAX) / 9))));
      if (/[\uD800-\uDBFF]$/.test(b)) b = b.slice(0, -1);  /* never split a surrogate pair */
      url = head + encodeURIComponent(b + ' …');
    }
    return url;
  };

  var dialog = null;
  function closeDialog() {
    if (!dialog) return;
    dialog.classList.remove('open');
    document.removeEventListener('keydown', onKey);
    if (dialog._returnFocus && dialog._returnFocus.focus) { try { dialog._returnFocus.focus(); } catch (e) {} }
  }
  function onKey(e) { if (e.key === 'Escape') closeDialog(); }

  /* Single entry point for notifications to the couple. Today: preview
     dialog + optional mailto link. Later: replace with a server call. */
  W.notify = function (mail) {
    var cfg = C().mail || {};
    var full = {
      to: cfg.to || 'brautpaar@example.ch',
      subject: (cfg.subjectPrefix ? cfg.subjectPrefix + ' ' : '') + mail.subject,
      body: mail.body
    };
    full.mailto = W.buildMailto(full.to, full.subject, full.body);
    W.lastMail = full;

    if (!dialog) {
      dialog = document.createElement('div');
      dialog.className = 'wl-dialog';
      dialog.innerHTML =
        '<div class="wl-dialog__box" role="dialog" aria-modal="true" aria-labelledby="wl-dialog-title">' +
          '<h2 id="wl-dialog-title" data-i18n="mail.title"></h2>' +
          '<p class="wl-dialog__intro" data-i18n="mail.intro"></p>' +
          '<dl class="wl-dialog__meta"><dt data-i18n="mail.to"></dt><dd class="js-to" dir="ltr"></dd>' +
          '<dt data-i18n="mail.subject"></dt><dd class="js-subject" lang="de" dir="ltr"></dd></dl>' +
          '<pre class="wl-dialog__body js-body" lang="de" dir="ltr"></pre>' +
          '<p class="wl-dialog__mock" data-i18n="mail.mock"></p>' +
          '<div class="wl-dialog__actions">' +
            '<a class="wl-btn js-mailto" href="#" data-i18n="mail.send"></a>' +
            '<button type="button" class="wl-btn wl-btn--ghost js-close" data-i18n="mail.close"></button>' +
          '</div>' +
        '</div>';
      dialog.addEventListener('click', function (e) {
        if (e.target === dialog || e.target.closest('.js-close')) closeDialog();
      });
      document.body.appendChild(dialog);
    }
    W.translate(dialog);
    dialog.querySelector('.js-to').textContent = full.to;
    dialog.querySelector('.js-subject').textContent = full.subject;
    dialog.querySelector('.js-body').textContent = full.body;
    dialog.querySelector('.js-mailto').setAttribute('href', full.mailto);
    dialog._returnFocus = document.activeElement;
    dialog.classList.add('open');
    document.addEventListener('keydown', onKey);
    var closeBtn = dialog.querySelector('.js-close');
    setTimeout(function () { try { closeBtn.focus(); } catch (e) {} }, 0);
    return full;
  };

  function guestLine() {
    return 'Gast: ' + W.guest.name + ' (Code ' + W.guest.code + ')';
  }

  function rsvpMail(info, data) {
    var when = info.dateTo
      ? W.formatDate(info.date, 'long', 'de') + ' – ' + W.formatDate(info.dateTo, 'long', 'de')
      : W.formatDate(info.date, 'long', 'de') + (info.time ? ', ' + info.time + ' Uhr' : '');
    var lines = [
      'Hallo Jana, hallo Claudio',
      '',
      W.guest.name + (data.status === 'yes'
        ? ' kommt zu «' + info.rawTitle + '» – ' + data.persons + ' Person(en).'
        : ' kann leider nicht zu «' + info.rawTitle + '» kommen.'),
      '',
      'Anlass: ' + info.rawTitle + ' (' + when + ')',
      'Antwort: ' + (data.status === 'yes' ? 'Zusage' : 'Absage'),
      data.status === 'yes' ? 'Personen: ' + data.persons : null,
      data.note ? 'Bemerkung: ' + data.note : null,
      data.changed ? '(Geänderte Antwort)' : null,
      '',
      guestLine(),
      'Gesendet über die Hochzeitswebsite (' + document.body.getAttribute('data-wedding') + ')'
    ];
    return {
      subject: (data.status === 'yes' ? 'Zusage' : 'Absage') + ' ' + info.rawTitle + ' – ' + W.guest.name,
      body: lines.filter(function (l) { return l !== null; }).join('\n')
    };
  }

  function giftMail(item, reserved) {
    var title = W.pick(item.title, 'de');
    return {
      subject: (reserved ? 'Geschenk reserviert: ' : 'Geschenk freigegeben: ') + title,
      body: [
        'Hallo Jana, hallo Claudio',
        '',
        W.guest.name + (reserved ? ' hat «' + title + '» reserviert.' : ' hat die Reservation für «' + title + '» wieder freigegeben.'),
        '',
        'Geschenk: ' + title + ' (ca. CHF ' + item.price + ')',
        '',
        guestLine(),
        'Gesendet über die Hochzeitswebsite (' + document.body.getAttribute('data-wedding') + ')'
      ].join('\n')
    };
  }

  /* -------------------------------------------------------------- RSVP */
  function storageHint() {
    return W.store.persistent ? '' : '<p class="wl-hint" role="status">' + esc(W.t('store.unavailable')) + '</p>';
  }

  function statusText(r) {
    if (!r) return W.t('rsvp.status.none');
    return r.status === 'yes' ? W.t('rsvp.status.yes', null, { n: r.persons }) : W.t('rsvp.status.no');
  }

  /* compact = form sits inside its own event section, so the header shows
     "An- und Abmeldung" + deadline instead of repeating title/date/place */
  function renderEvent(id, flash, compact) {
    var info = eventInfo(id);
    var r = W.getRsvp(id);
    var max = Math.max(1, parseInt(W.guest.maxPersons, 10) || 1);
    var when = info.dateTo
      ? W.formatDate(info.date, 'dm') + ' – ' + W.formatDate(info.dateTo, 'long')
      : W.formatDate(info.date, 'full') + (info.time ? ' · ' + info.time : '');
    var opts = '';
    for (var n = 1; n <= max; n++) {
      opts += '<option value="' + n + '"' + (r && r.status === 'yes' && r.persons === n ? ' selected' : '') + '>' + n + '</option>';
    }
    var p = 'wr-' + id;
    var st = r ? r.status : '';
    return '' +
      '<article class="wr-event' + (st ? ' is-' + st : '') + '" data-event="' + id + '">' +
        '<header class="wr-event__head">' +
          (compact
            ? '<h3 class="wr-event__title">' + esc(W.t('rsvp.title')) + '</h3>' +
              '<p class="wr-event__meta">' + esc(W.t('rsvp.lead')) + '</p>'
            : '<h3 class="wr-event__title">' + esc(W.pick(info.title)) + '</h3>' +
              '<p class="wr-event__meta">' + esc(when) + (info.place ? ' · ' + esc(W.pick(info.place)) : '') + '</p>') +
          '<p class="wr-status wr-status--' + (st || 'none') + '">' + esc(statusText(r)) + '</p>' +
        '</header>' +
        '<form class="wr-form" novalidate>' +
          '<fieldset class="wr-choice"><legend>' + esc(W.t('rsvp.question')) + '</legend>' +
            '<label class="wr-opt"><input type="radio" name="' + p + '-status" value="yes"' + (st === 'yes' ? ' checked' : '') + '><span>' + esc(W.t('rsvp.yes')) + '</span></label>' +
            '<label class="wr-opt"><input type="radio" name="' + p + '-status" value="no"' + (st === 'no' ? ' checked' : '') + '><span>' + esc(W.t('rsvp.no')) + '</span></label>' +
          '</fieldset>' +
          '<div class="wr-row">' +
            '<label class="wr-field wr-persons"' + (st === 'no' ? ' hidden' : '') + '><span>' + esc(W.t('rsvp.persons')) + '</span>' +
              '<select name="persons">' + opts + '</select></label>' +
            '<label class="wr-field wr-note"><span>' + esc(W.t('rsvp.note')) + '</span>' +
              '<textarea name="note" rows="2" maxlength="500" placeholder="' + esc(W.t('rsvp.notePh')) + '">' + esc(r && r.note || '') + '</textarea></label>' +
          '</div>' +
          '<p class="wr-error" role="alert"></p>' +
          '<div class="wr-actions"><button type="submit" class="wl-btn">' + esc(W.t(r ? 'rsvp.update' : 'rsvp.submit')) + '</button>' +
          (flash ? '<span class="wr-saved" role="status">' + esc(W.t('rsvp.saved')) + '</span>' : '') + '</div>' +
        '</form>' +
      '</article>';
  }

  function rsvpIds() {
    return EVENT_IDS.filter(function (id) { return W.hasAccess(id); });
  }

  /* <div data-rsvp="apero"> renders only that event's form (inside the
     event section); a bare <div data-rsvp> renders all unlocked events. */
  function renderRsvp(flashId) {
    var boxes = document.querySelectorAll('[data-rsvp]');
    for (var i = 0; i < boxes.length; i++) {
      var only = boxes[i].getAttribute('data-rsvp');
      var ids = only ? (W.hasAccess(only) ? [only] : []) : rsvpIds();
      boxes[i].innerHTML = ids.length
        ? storageHint() + ids.map(function (id) { return renderEvent(id, id === flashId, !!only); }).join('')
        : '';
    }
  }

  /* "Jetzt antworten" links without a fixed target ([data-rsvp-link]) jump
     to the first form this guest has; removed when there is none. */
  function wireRsvpLinks() {
    var first = null;
    var boxes = document.querySelectorAll('[data-rsvp]');
    for (var i = 0; i < boxes.length && !first; i++) {
      if (boxes[i].id && boxes[i].querySelector('[data-event]')) first = boxes[i];
    }
    var links = document.querySelectorAll('[data-rsvp-link]');
    for (var j = 0; j < links.length; j++) {
      if (first) links[j].setAttribute('href', '#' + first.id);
      else if (links[j].parentNode) links[j].parentNode.removeChild(links[j]);
    }
  }

  function onRsvpChange(e) {
    var radio = e.target;
    if (!radio.matches || !radio.matches('.wr-choice input[type=radio]')) return;
    var form = radio.closest('form');
    var persons = form.querySelector('.wr-persons');
    if (persons) persons.hidden = radio.value === 'no';
    form.querySelector('.wr-error').textContent = '';
  }

  function onRsvpSubmit(e) {
    var form = e.target;
    if (!form.matches || !form.matches('.wr-form')) return;
    e.preventDefault();
    var art = form.closest('[data-event]');
    var id = art.getAttribute('data-event');
    if (!W.hasAccess(id)) return;
    var err = form.querySelector('.wr-error');
    var checked = form.querySelector('.wr-choice input:checked');
    if (!checked) { err.textContent = W.t('rsvp.err.choice'); form.querySelector('.wr-choice input').focus(); return; }
    var status = checked.value;
    var persons = 0;
    if (status === 'yes') {
      persons = parseInt(form.querySelector('select[name=persons]').value, 10);
      var max = Math.max(1, parseInt(W.guest.maxPersons, 10) || 1);
      if (!(persons >= 1 && persons <= max)) { err.textContent = W.t('rsvp.err.persons'); return; }
    }
    var note = String(form.querySelector('textarea[name=note]').value || '').trim().slice(0, 500);
    var prev = W.getRsvp(id);
    var data = { status: status, persons: persons, note: note };
    W.saveRsvp(id, data);
    data.changed = !!prev;
    renderRsvp(id);
    W.notify(rsvpMail(eventInfo(id), data));
  }

  /* ---------------------------------------------------------- wishlist */
  var ICONS = {
    gift: '<path d="M3 8h18v4H3z"/><path d="M5 12v9h14v-9M12 8v13"/><path d="M12 8S9.5 3 7 4.2 8 8 12 8s5-2.6 5-3.8C14.5 3 12 8 12 8Z"/>',
    cup: '<path d="M4 9h13v5a5 5 0 0 1-5 5H9a5 5 0 0 1-5-5V9Z"/><path d="M17 11h1.5a2.5 2.5 0 0 1 0 5H17M8 3c0 1.5 1 1.5 1 3M12 3c0 1.5 1 1.5 1 3"/>',
    pot: '<path d="M4 10h16v4a6 6 0 0 1-6 6h-4a6 6 0 0 1-6-6v-4Z"/><path d="M2 10h20M9 6l3-3 3 3"/>',
    bike: '<circle cx="5.5" cy="16.5" r="3.5"/><circle cx="18.5" cy="16.5" r="3.5"/><path d="M5.5 16.5 9 9h6l3.5 7.5M9 9 7.5 6H5M12 16.5 15 9"/>',
    heart: '<path d="M12 21s-7-4.4-9.2-8.6C1 9 2.7 5 6.5 5 9 5 12 8 12 8s3-3 5.5-3C21.3 5 23 9 21.2 12.4 19 16.6 12 21 12 21Z"/>',
    leaf: '<path d="M5 19c0-8 5-14 15-14 0 10-6 15-14 15"/><path d="M5 19 14 10"/>',
    wine: '<path d="M7 3h10l-1 7a4 4 0 0 1-8 0L7 3Z"/><path d="M12 14v7M8 21h8"/>',
    plane: '<path d="M2 13l20-8-6 16-4-7-10-1Z"/><path d="M12 14l4-4"/>'
  };

  function renderWishlist() {
    var boxes = document.querySelectorAll('[data-wishlist]');
    if (!boxes.length) return;
    if (!W.hasAccess('wunschliste')) {
      for (var j = 0; j < boxes.length; j++) boxes[j].innerHTML = '';
      return;
    }
    var html = storageHint() + '<div class="ww-grid">' + (C().wishlist || []).map(function (it) {
      var mine = !!W.getGift(it.id);
      return '<article class="ww-item' + (mine ? ' is-mine' : '') + '" data-gift="' + esc(it.id) + '">' +
        '<div class="ww-ico" aria-hidden="true"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round">' + (ICONS[it.icon] || ICONS.gift) + '</svg></div>' +
        '<h3 class="ww-title">' + esc(W.pick(it.title)) + '</h3>' +
        (it.text ? '<p class="ww-text">' + esc(W.pick(it.text)) + '</p>' : '') +
        '<p class="ww-price" dir="auto">' + esc(W.t('wish.price', null, { p: it.price })) + '</p>' +
        (mine ? '<p class="ww-badge">' + esc(W.t('wish.mine')) + '</p>' : '') +
        '<button type="button" class="wl-btn' + (mine ? ' wl-btn--ghost' : '') + '" data-gift-action="' + (mine ? 'release' : 'reserve') + '">' +
          esc(W.t(mine ? 'wish.release' : 'wish.reserve')) + '</button>' +
      '</article>';
    }).join('') + '</div><p class="ww-note">' + esc(W.t('wish.note')) + '</p>';
    for (var i = 0; i < boxes.length; i++) boxes[i].innerHTML = html;
  }

  function onGiftClick(e) {
    var btn = e.target.closest && e.target.closest('[data-gift-action]');
    if (!btn || !W.hasAccess('wunschliste')) return;
    var id = btn.closest('[data-gift]').getAttribute('data-gift');
    var item = (C().wishlist || []).filter(function (x) { return x.id === id; })[0];
    if (!item) return;
    var reserve = btn.getAttribute('data-gift-action') === 'reserve';
    W.setGift(id, reserve);
    renderWishlist();
    W.notify(giftMail(item, reserve));
  }

  /* Keep unsaved form input across a language re-render */
  function captureDrafts() {
    var out = {};
    var arts = document.querySelectorAll('[data-rsvp] [data-event]');
    for (var i = 0; i < arts.length; i++) {
      var a = arts[i];
      var checked = a.querySelector('.wr-choice input:checked');
      var sel = a.querySelector('select[name=persons]');
      var note = a.querySelector('textarea[name=note]');
      out[a.getAttribute('data-event')] = {
        status: checked ? checked.value : null,
        persons: sel ? sel.value : null,
        note: note ? note.value : null
      };
    }
    return out;
  }
  function restoreDrafts(drafts) {
    var arts = document.querySelectorAll('[data-rsvp] [data-event]');
    for (var i = 0; i < arts.length; i++) {
      var a = arts[i];
      var d = drafts[a.getAttribute('data-event')];
      if (!d) continue;
      var radios = a.querySelectorAll('.wr-choice input[type=radio]');
      for (var j = 0; j < radios.length; j++) radios[j].checked = radios[j].value === d.status;
      var persons = a.querySelector('.wr-persons');
      if (persons) persons.hidden = d.status === 'no';
      var sel = a.querySelector('select[name=persons]');
      if (sel && d.persons !== null) sel.value = d.persons;
      var note = a.querySelector('textarea[name=note]');
      if (note && d.note !== null) note.value = d.note;
    }
  }

  /* -------------------------------------------------------------- init */
  W.renderResponses = function () { renderRsvp(); renderWishlist(); };

  function start() {
    if (!W.guest) return;
    W.renderResponses();
    wireRsvpLinks();
    document.addEventListener('change', onRsvpChange);
    document.addEventListener('submit', onRsvpSubmit);
    document.addEventListener('click', onGiftClick);
    document.addEventListener('wedding:langchange', function () {
      var drafts = captureDrafts();
      W.renderResponses();
      restoreDrafts(drafts);
      if (dialog) W.translate(dialog);
    });
  }

  function boot() {
    if (!document.body || !document.body.hasAttribute('data-wedding')) return;
    if (W.onReady) W.onReady(start);
    else document.addEventListener('wedding:ready', start);
  }
  if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', boot);
  else boot();
})();
