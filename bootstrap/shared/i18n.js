/* =====================================================================
   Wedding i18n — DE (default) / FR / AR, shared by both prototypes.
   - Wedding.t(key, lang, vars)  -> string, German fallback
   - [data-i18n] text, [data-i18n-html] trusted HTML, [data-i18n-attr]
   - [data-c] / [data-c-href] / [data-c-list] / [data-fdate] bind content.js
   - sets <html lang/dir>, swaps Bootstrap to its RTL build, loads an
     Arabic webfont, fires `wedding:langchange` on document
   Also provides Wedding.createStore (localStorage with in-memory fallback).
   ===================================================================== */
(function () {
  'use strict';

  var W = window.Wedding = window.Wedding || {};
  var LANGS = ['de', 'fr', 'ar'];
  var LANG_LABEL = { de: 'DE', fr: 'FR', ar: 'ع' };
  var LOCALE = { de: 'de-CH', fr: 'fr-CH', ar: 'ar-u-nu-latn' };
  var LANG_KEY = 'wedding:lang';

  /* Base URL of the shared folder (for images), derived from this script */
  var me = document.currentScript && document.currentScript.src;
  W.sharedBase = me ? me.replace(/[^/]*$/, '') : '';
  W.img = function (name) { return W.sharedBase + 'img/' + name + '.jpg'; };

  /* ------------------------------------------------------------ storage */
  W.createStore = function (getBackend) {
    var mem = {};
    var backend = null;
    var store = { persistent: false };
    try {
      backend = getBackend ? getBackend() : window.localStorage;
      var probe = '__wedding_probe__';
      backend.setItem(probe, '1');
      backend.removeItem(probe);
      store.persistent = true;
    } catch (e) { backend = null; }

    store.get = function (k) {
      if (backend) {
        try { var v = backend.getItem(k); return v === null ? (k in mem ? mem[k] : null) : v; }
        catch (e) { store.persistent = false; }
      }
      return k in mem ? mem[k] : null;
    };
    store.set = function (k, v) {
      v = String(v);
      mem[k] = v;
      if (backend) {
        try { backend.setItem(k, v); return true; }
        catch (e) { store.persistent = false; }
      }
      return false;
    };
    store.remove = function (k) {
      delete mem[k];
      if (backend) { try { backend.removeItem(k); } catch (e) { store.persistent = false; } }
    };
    store.getJSON = function (k) {
      var v = store.get(k);
      if (v === null) return null;
      try { return JSON.parse(v); } catch (e) { return null; }
    };
    store.setJSON = function (k, v) { return store.set(k, JSON.stringify(v)); };
    return store;
  };
  W.store = W.createStore();

  /* --------------------------------------------------------- dictionaries */
  var UI = {
    de: {
      'skip': 'Zum Inhalt springen',
      'nav.home': 'Start', 'nav.story': 'Geschichte', 'nav.couple': 'Brautpaar',
      'nav.apero': 'Apéro', 'nav.hochzeit': 'Hochzeit', 'nav.gallery': 'Galerie',
      'nav.party': 'Trauzeugen', 'nav.travel': 'Anreise', 'nav.ferien': 'Ferien',
      'nav.wunschliste': 'Wünsche', 'nav.rsvp': 'Antwort', 'nav.logout': 'Abmelden',
      'nav.menuOpen': 'Menü öffnen', 'nav.menuClose': 'Menü schliessen', 'nav.primary': 'Hauptnavigation',
      'lang.label': 'Sprache', 'lang.de': 'Deutsch', 'lang.fr': 'Français', 'lang.ar': 'العربية',
      'common.map': 'Karte öffnen', 'common.rsvp': 'Jetzt antworten', 'common.program': 'Programm',
      'common.home': 'Zur Startseite',
      'cd.days': 'Tage', 'cd.hours': 'Stunden', 'cd.mins': 'Minuten', 'cd.secs': 'Sekunden',
      'cd.chip': 'Tage bis zum Fest', 'cd.title': 'Bis zur Hochzeit', 'cd.label': 'Countdown bis zur Hochzeit',
      'login.pre': 'Willkommen zu unserer Hochzeit',
      'login.label': 'Dein persönlicher Code',
      'login.placeholder': 'Code eingeben',
      'login.submit': 'Eintreten',
      'login.help': 'Den Code findest du auf deiner Einladung.',
      'login.error': 'Diesen Code kennen wir leider nicht. Bitte prüfe die Schreibweise.',
      'login.empty': 'Bitte gib deinen Code ein.',
      'rsvp.question': 'Bist du dabei?',
      'rsvp.yes': 'Ja, gerne', 'rsvp.no': 'Leider nicht',
      'rsvp.persons': 'Anzahl Personen',
      'rsvp.note': 'Bemerkung (optional)',
      'rsvp.notePh': 'z. B. Allergien, Kinder, Fragen',
      'rsvp.submit': 'Antwort senden', 'rsvp.update': 'Antwort ändern',
      'rsvp.status.none': 'Noch keine Antwort',
      'rsvp.status.yes': 'Zugesagt · {n} Person(en)',
      'rsvp.status.no': 'Abgesagt',
      'rsvp.err.choice': 'Bitte wähle Zu- oder Absage.',
      'rsvp.err.persons': 'Bitte wähle die Anzahl Personen.',
      'rsvp.saved': 'Danke! Deine Antwort ist gespeichert.',
      'wish.reserve': 'Reservieren', 'wish.release': 'Freigeben',
      'wish.mine': 'Von dir reserviert', 'wish.price': 'ca. CHF {p}',
      'wish.note': 'Prototyp: Reservationen werden nur in deinem Browser gespeichert.',
      'mail.title': 'E-Mail-Vorschau',
      'mail.intro': 'Diese Benachrichtigung geht an Jana & Claudio:',
      'mail.to': 'An', 'mail.subject': 'Betreff', 'mail.body': 'Text',
      'mail.send': 'Per Mail senden', 'mail.close': 'Schliessen',
      'lb.close': 'Schliessen', 'lb.prev': 'Vorheriges Foto', 'lb.next': 'Nächstes Foto', 'lb.open': 'Foto gross anzeigen',
      'mail.mock': 'Prototyp: Es wird nichts automatisch versendet.',
      'store.unavailable': 'Speichern im Browser ist nicht möglich (z. B. privater Modus). Deine Antworten gelten nur für diese Sitzung.',
      /* template credits (uiCookies licence) – identical in every language */
      'footer.credit': '&copy; 2026 <a href="https://uicookies.com/">uiCookies:Wedding</a>. All Rights Reserved. Designed &amp; Developed by <a href="https://uicookies.com">uicookies.com</a>',
      'footer.creditEverly': 'Free template by <a href="https://uicookies.com/">uiCookies</a>'
    },
    fr: {
      'skip': 'Aller au contenu',
      'nav.home': 'Accueil', 'nav.story': 'Histoire', 'nav.couple': 'Les mariés',
      'nav.apero': 'Apéritif', 'nav.hochzeit': 'Mariage', 'nav.gallery': 'Galerie',
      'nav.party': 'Témoins', 'nav.travel': 'Accès', 'nav.ferien': 'Vacances',
      'nav.wunschliste': 'Souhaits', 'nav.rsvp': 'Réponse', 'nav.logout': 'Se déconnecter',
      'nav.menuOpen': 'Ouvrir le menu', 'nav.menuClose': 'Fermer le menu', 'nav.primary': 'Navigation principale',
      'lang.label': 'Langue',
      'common.map': 'Ouvrir la carte', 'common.rsvp': 'Répondre maintenant', 'common.program': 'Programme',
      'common.home': 'Vers l’accueil',
      'cd.days': 'Jours', 'cd.hours': 'Heures', 'cd.mins': 'Minutes', 'cd.secs': 'Secondes',
      'cd.chip': 'jours avant la fête', 'cd.title': 'Avant le mariage', 'cd.label': 'Compte à rebours jusqu’au mariage',
      'login.pre': 'Bienvenue à notre mariage',
      'login.label': 'Votre code personnel',
      'login.placeholder': 'Saisir le code',
      'login.submit': 'Entrer',
      'login.help': 'Vous trouverez le code sur votre invitation.',
      'login.error': 'Nous ne connaissons pas ce code. Merci de vérifier l’orthographe.',
      'login.empty': 'Merci de saisir votre code.',
      'rsvp.question': 'Serez-vous des nôtres ?',
      'rsvp.yes': 'Oui, avec plaisir', 'rsvp.no': 'Malheureusement pas',
      'rsvp.persons': 'Nombre de personnes',
      'rsvp.note': 'Remarque (facultatif)',
      'rsvp.notePh': 'p. ex. allergies, enfants, questions',
      'rsvp.submit': 'Envoyer la réponse', 'rsvp.update': 'Modifier la réponse',
      'rsvp.status.none': 'Pas encore de réponse',
      'rsvp.status.yes': 'Accepté · {n} personne(s)',
      'rsvp.status.no': 'Décliné',
      'rsvp.err.choice': 'Merci de choisir oui ou non.',
      'rsvp.err.persons': 'Merci de choisir le nombre de personnes.',
      'rsvp.saved': 'Merci ! Votre réponse est enregistrée.',
      'wish.reserve': 'Réserver', 'wish.release': 'Libérer',
      'wish.mine': 'Réservé par vous', 'wish.price': 'env. CHF {p}',
      'wish.note': 'Prototype : les réservations ne sont enregistrées que dans votre navigateur.',
      'mail.title': 'Aperçu de l’e-mail',
      'mail.intro': 'Cette notification est envoyée à Jana & Claudio :',
      'mail.to': 'À', 'mail.subject': 'Objet', 'mail.body': 'Texte',
      'mail.send': 'Envoyer par e-mail', 'mail.close': 'Fermer',
      'lb.close': 'Fermer', 'lb.prev': 'Photo précédente', 'lb.next': 'Photo suivante', 'lb.open': 'Agrandir la photo',
      'mail.mock': 'Prototype : rien n’est envoyé automatiquement.',
      'store.unavailable': 'Impossible d’enregistrer dans le navigateur (p. ex. mode privé). Vos réponses ne valent que pour cette session.'
    },
    ar: {
      'skip': 'انتقل إلى المحتوى',
      'nav.home': 'الرئيسية', 'nav.story': 'قصتنا', 'nav.couple': 'العروسان',
      'nav.apero': 'الاستقبال', 'nav.hochzeit': 'الزفاف', 'nav.gallery': 'الصور',
      'nav.party': 'الشهود', 'nav.travel': 'الوصول', 'nav.ferien': 'العطلة',
      'nav.wunschliste': 'الأمنيات', 'nav.rsvp': 'الرد', 'nav.logout': 'تسجيل الخروج',
      'nav.menuOpen': 'افتح القائمة', 'nav.menuClose': 'أغلق القائمة', 'nav.primary': 'التنقل الرئيسي',
      'lang.label': 'اللغة',
      'common.map': 'افتح الخريطة', 'common.rsvp': 'ردّ الآن', 'common.program': 'البرنامج',
      'common.home': 'إلى الصفحة الرئيسية',
      'cd.days': 'أيام', 'cd.hours': 'ساعات', 'cd.mins': 'دقائق', 'cd.secs': 'ثوانٍ',
      'cd.chip': 'يومًا حتى الحفل', 'cd.title': 'حتى الزفاف', 'cd.label': 'العدّ التنازلي حتى الزفاف',
      'login.pre': 'أهلًا بكم في حفل زفافنا',
      'login.label': 'رمزك الشخصي',
      'login.placeholder': 'أدخل الرمز',
      'login.submit': 'دخول',
      'login.help': 'تجد الرمز على بطاقة الدعوة.',
      'login.error': 'هذا الرمز غير معروف لدينا. يرجى التحقق من كتابته.',
      'login.empty': 'يرجى إدخال رمزك.',
      'rsvp.question': 'هل ستحضر؟',
      'rsvp.yes': 'نعم، بكل سرور', 'rsvp.no': 'للأسف لا',
      'rsvp.persons': 'عدد الأشخاص',
      'rsvp.note': 'ملاحظة (اختياري)',
      'rsvp.notePh': 'مثلًا حساسية، أطفال، أسئلة',
      'rsvp.submit': 'أرسل الرد', 'rsvp.update': 'عدّل الرد',
      'rsvp.status.none': 'لا يوجد رد بعد',
      'rsvp.status.yes': 'تأكيد الحضور · {n} شخص',
      'rsvp.status.no': 'الاعتذار عن الحضور',
      'rsvp.err.choice': 'يرجى اختيار الحضور أو الاعتذار.',
      'rsvp.err.persons': 'يرجى اختيار عدد الأشخاص.',
      'rsvp.saved': 'شكرًا! تم حفظ ردّك.',
      'wish.reserve': 'احجز', 'wish.release': 'ألغِ الحجز',
      'wish.mine': 'محجوزة من قبلك', 'wish.price': 'نحو {p} فرنك سويسري',
      'wish.note': 'نموذج أولي: تُحفظ الحجوزات في متصفحك فقط.',
      'mail.title': 'معاينة البريد الإلكتروني',
      'mail.intro': 'يُرسل هذا الإشعار إلى جانا وكلاوديو:',
      'mail.to': 'إلى', 'mail.subject': 'الموضوع', 'mail.body': 'النص',
      'mail.send': 'أرسل بالبريد', 'mail.close': 'إغلاق',
      'lb.close': 'إغلاق', 'lb.prev': 'الصورة السابقة', 'lb.next': 'الصورة التالية', 'lb.open': 'عرض الصورة بحجم كبير',
      'mail.mock': 'نموذج أولي: لا يُرسل أي شيء تلقائيًا.',
      'store.unavailable': 'لا يمكن الحفظ في المتصفح (مثلًا في الوضع الخاص). تسري ردودك على هذه الجلسة فقط.'
    }
  };

  W.dict = {};
  function buildDict() {
    var texts = (window.WeddingContent && window.WeddingContent.texts) || {};
    LANGS.forEach(function (l) {
      var d = {};
      var k;
      for (k in UI[l]) d[k] = UI[l][k];
      for (k in (texts[l] || {})) d[k] = texts[l][k];
      W.dict[l] = d;
    });
  }
  buildDict();

  W.langs = LANGS.slice();

  W.t = function (key, lang, vars) {
    lang = lang || W.lang || 'de';
    var d = W.dict[lang] || {};
    var s = Object.prototype.hasOwnProperty.call(d, key) ? d[key]
      : (W.dict.de && Object.prototype.hasOwnProperty.call(W.dict.de, key) ? W.dict.de[key] : key);
    if (vars) {
      s = s.replace(/\{(\w+)\}/g, function (m, v) { return v in vars ? vars[v] : m; });
    }
    return s;
  };

  /* Pick the current language from a { de, fr, ar } object (DE fallback) */
  W.pick = function (v, lang) {
    lang = lang || W.lang || 'de';
    if (v && typeof v === 'object' && !Array.isArray(v) && ('de' in v)) {
      return v[lang] != null && v[lang] !== '' ? v[lang] : v.de;
    }
    return v;
  };

  /* Resolve "events.apero.place" in WeddingContent (array items by id) */
  W.content = function (path) {
    var cur = window.WeddingContent;
    var parts = String(path).split('.');
    for (var i = 0; i < parts.length && cur != null; i++) {
      var p = parts[i];
      if (Array.isArray(cur)) {
        var found = null;
        for (var j = 0; j < cur.length; j++) { if (cur[j] && cur[j].id === p) { found = cur[j]; break; } }
        cur = found !== null ? found : cur[p];
      } else {
        cur = cur[p];
      }
    }
    return cur;
  };

  var DATE_STYLES = {
    full: { weekday: 'long', day: 'numeric', month: 'long', year: 'numeric' },
    long: { day: 'numeric', month: 'long', year: 'numeric' },
    dm: { day: 'numeric', month: 'long' },
    short: { day: '2-digit', month: '2-digit', year: 'numeric' }
  };
  W.formatDate = function (iso, style, lang) {
    lang = lang || W.lang || 'de';
    var d = /^\d{4}-\d{2}-\d{2}$/.test(iso) ? new Date(iso + 'T12:00:00') : new Date(iso);
    if (isNaN(d.getTime())) return String(iso);
    var opts = DATE_STYLES[style] || DATE_STYLES.long;
    try {
      return new Intl.DateTimeFormat(LOCALE[lang] || 'de-CH', opts).format(d);
    } catch (e) {
      return d.toLocaleDateString();
    }
  };

  /* ------------------------------------------------------------ apply */
  function each(root, sel, fn) {
    var list = root.querySelectorAll(sel);
    for (var i = 0; i < list.length; i++) fn(list[i]);
    if (root.matches && root.matches(sel)) fn(root);
  }

  function ensureArabicFont() {
    if (document.getElementById('wedding-font-ar')) return;
    var link = document.createElement('link');
    link.id = 'wedding-font-ar';
    link.rel = 'stylesheet';
    link.href = 'https://fonts.googleapis.com/css2?family=Noto+Naskh+Arabic:wght@400;500;600;700&family=Reem+Kufi:wght@400;500;600&display=swap';
    document.head.appendChild(link);
  }

  function swapBootstrap(rtl) {
    var link = document.querySelector('link[data-bs-css]');
    if (!link) return;
    var href = link.getAttribute('href');
    var want = rtl ? href.replace(/bootstrap(\.rtl)?\.min\.css/, 'bootstrap.rtl.min.css')
                   : href.replace(/bootstrap(\.rtl)?\.min\.css/, 'bootstrap.min.css');
    if (want !== href) link.setAttribute('href', want);
  }

  function renderLangSwitch(el) {
    if (!el.getAttribute('data-rendered')) {
      el.setAttribute('data-rendered', '1');
      el.setAttribute('role', 'group');
      LANGS.forEach(function (l) {
        var b = document.createElement('button');
        b.type = 'button';
        b.className = 'wl-lang__btn';
        b.setAttribute('data-set-lang', l);
        b.setAttribute('lang', l);
        b.textContent = LANG_LABEL[l];
        el.appendChild(b);
      });
    }
    el.setAttribute('aria-label', W.t('lang.label'));
    var btns = el.querySelectorAll('[data-set-lang]');
    for (var i = 0; i < btns.length; i++) {
      var l = btns[i].getAttribute('data-set-lang');
      btns[i].setAttribute('aria-pressed', l === W.lang ? 'true' : 'false');
      btns[i].setAttribute('aria-label', W.t('lang.' + l, l));
      btns[i].setAttribute('title', W.t('lang.' + l, l));
    }
  }

  W.translate = function (root) {
    root = root || document;
    var lang = W.lang;
    each(root, '[data-i18n]', function (el) { el.textContent = W.t(el.getAttribute('data-i18n'), lang); });
    each(root, '[data-i18n-html]', function (el) { el.innerHTML = W.t(el.getAttribute('data-i18n-html'), lang); });
    each(root, '[data-i18n-attr]', function (el) {
      el.getAttribute('data-i18n-attr').split(';').forEach(function (pair) {
        var p = pair.split(':');
        if (p.length === 2) el.setAttribute(p[0].trim(), W.t(p[1].trim(), lang));
      });
    });
    each(root, '[data-c]', function (el) {
      var v = W.pick(W.content(el.getAttribute('data-c')), lang);
      el.textContent = v == null ? '' : v;
    });
    each(root, '[data-c-href]', function (el) {
      var v = W.content(el.getAttribute('data-c-href'));
      if (v) el.setAttribute('href', v);
    });
    each(root, '[data-c-list]', function (el) {
      var items = W.content(el.getAttribute('data-c-list')) || [];
      el.innerHTML = '';
      items.forEach(function (it) {
        var li = document.createElement('li');
        var b = document.createElement('b');
        b.className = 'prog-time';
        b.textContent = it.time;
        var s = document.createElement('span');
        s.textContent = W.pick(it.text, lang);
        li.appendChild(b);
        li.appendChild(s);
        el.appendChild(li);
      });
    });
    each(root, '[data-fdate]', function (el) {
      var src = el.getAttribute('data-fdate');
      var iso = /^\d{4}-/.test(src) ? src : W.content(src);
      if (iso) el.textContent = W.formatDate(iso, el.getAttribute('data-fdate-style'), lang);
    });
    each(root, '[data-lang-switch]', renderLangSwitch);
  };

  W.setLang = function (lang, silent) {
    if (LANGS.indexOf(lang) < 0) lang = 'de';
    var changed = lang !== W.lang;
    W.lang = lang;
    var html = document.documentElement;
    html.setAttribute('lang', lang);
    html.setAttribute('dir', lang === 'ar' ? 'rtl' : 'ltr');
    if (lang === 'ar') ensureArabicFont();
    swapBootstrap(lang === 'ar');
    W.translate(document);
    var title = W.t('meta.title', lang);
    if (title !== 'meta.title') document.title = title;
    W.store.set(LANG_KEY, lang);
    if (changed && !silent) {
      var ev;
      try { ev = new CustomEvent('wedding:langchange', { detail: { lang: lang } }); }
      catch (e) { ev = document.createEvent('CustomEvent'); ev.initCustomEvent('wedding:langchange', false, false, { lang: lang }); }
      document.dispatchEvent(ev);
    }
  };

  /* initial language: stored choice, else German */
  W.lang = null;
  var initial = W.store.get(LANG_KEY);
  W.lang = LANGS.indexOf(initial) >= 0 ? initial : 'de';
  /* Set lang/dir + Bootstrap build right away (scripts sit at the end of
     <body>, so the DOM is parsed) to avoid an LTR flash for Arabic. */
  (function early() {
    var html = document.documentElement;
    html.setAttribute('lang', W.lang);
    html.setAttribute('dir', W.lang === 'ar' ? 'rtl' : 'ltr');
    if (W.lang === 'ar') ensureArabicFont();
    swapBootstrap(W.lang === 'ar');
  })();

  document.addEventListener('click', function (e) {
    var b = e.target.closest && e.target.closest('[data-set-lang]');
    if (!b) return;
    e.preventDefault();
    W.setLang(b.getAttribute('data-set-lang'));
  });

  function init() { W.setLang(W.lang, true); }
  if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', init);
  else init();
})();
