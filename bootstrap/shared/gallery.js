/* =====================================================================
   Wedding gallery — per-event photo galleries + shared lightbox.
   Markup: <div data-gallery="events.apero.gallery"></div>
   The path points to an array of image names in content.js; the gallery
   is rendered after login (sections the guest may not see are already
   removed). Click opens a lightbox scoped to that gallery; arrow keys
   follow the reading direction (mirrored in Arabic).
   ===================================================================== */
(function () {
  'use strict';

  var W = window.Wedding = window.Wedding || {};
  var lb = null;
  var items = [];
  var cur = 0;
  var lastFocus = null;

  function buildLightbox() {
    lb = document.createElement('div');
    lb.className = 'wl-lightbox';
    lb.setAttribute('role', 'dialog');
    lb.setAttribute('aria-modal', 'true');
    lb.innerHTML =
      '<button type="button" class="lb-close" data-i18n-attr="aria-label:lb.close">&times;</button>' +
      '<button type="button" class="lb-prev" data-i18n-attr="aria-label:lb.prev">&#8249;</button>' +
      '<img alt="">' +
      '<button type="button" class="lb-next" data-i18n-attr="aria-label:lb.next">&#8250;</button>' +
      '<p class="lb-count" aria-live="polite"></p>';
    document.body.appendChild(lb);
    W.translate(lb);

    lb.addEventListener('click', function (e) {
      var t = e.target;
      if (t === lb || t.closest('.lb-close')) close();
      else if (t.closest('.lb-prev')) show(cur - 1);
      else if (t.closest('.lb-next')) show(cur + 1);
    });
    document.addEventListener('keydown', function (e) {
      if (!lb.classList.contains('open')) return;
      var rtl = document.documentElement.getAttribute('dir') === 'rtl';
      if (e.key === 'Escape') close();
      else if (e.key === 'ArrowLeft') show(cur + (rtl ? 1 : -1));
      else if (e.key === 'ArrowRight') show(cur + (rtl ? -1 : 1));
    });
    document.addEventListener('wedding:langchange', function () { W.translate(lb); });
  }

  function show(n) {
    cur = (n + items.length) % items.length;
    var a = items[cur];
    var img = lb.querySelector('img');
    var thumb = a.querySelector('img');
    img.src = a.getAttribute('href');
    img.alt = thumb ? thumb.alt : '';
    lb.querySelector('.lb-count').textContent = (cur + 1) + ' / ' + items.length;
  }

  function open(list, index) {
    if (!lb) buildLightbox();
    items = list;
    lastFocus = document.activeElement;
    show(index);
    lb.classList.add('open');
    try { lb.querySelector('.lb-close').focus(); } catch (e) {}
  }

  function close() {
    lb.classList.remove('open');
    lb.querySelector('img').removeAttribute('src');
    if (lastFocus && lastFocus.focus) { try { lastFocus.focus(); } catch (e) {} }
  }

  W.renderGalleries = function (root) {
    root = root || document;
    var boxes = root.querySelectorAll('[data-gallery]');
    for (var i = 0; i < boxes.length; i++) {
      var box = boxes[i];
      var names = W.content(box.getAttribute('data-gallery')) || [];
      if (!names.length) { box.innerHTML = ''; continue; }
      box.classList.add('wl-gallery');
      box.innerHTML =
        '<p class="wl-gallery__title" data-i18n="gallery.title"></p>' +
        '<div class="wl-gallery__grid">' +
        names.map(function (name) {
          var src = W.img(name);
          return '<a class="wl-gallery__item" href="' + src + '" data-i18n-attr="aria-label:lb.open">' +
            '<img src="' + src + '" alt="" loading="lazy" data-i18n-attr="alt:gallery.alt"></a>';
        }).join('') +
        '</div>';
      W.translate(box);
    }
  };

  document.addEventListener('click', function (e) {
    var a = e.target.closest && e.target.closest('.wl-gallery__item');
    if (!a) return;
    e.preventDefault();
    var list = Array.prototype.slice.call(a.closest('[data-gallery]').querySelectorAll('.wl-gallery__item'));
    open(list, list.indexOf(a));
  });

  function boot() {
    if (!document.body || !document.body.hasAttribute('data-wedding')) return;
    W.onReady(function () { W.renderGalleries(); });
  }
  if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', boot);
  else boot();
})();
