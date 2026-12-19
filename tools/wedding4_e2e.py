"""End-to-end check for the wedding4 "Fotoautomat & Collage" prototype (Playwright, Chrome).

Usage (static server must be running: npx --yes serve bootstrap -l 5173):
    uv run --with playwright python tools/wedding4_e2e.py [--base URL] [--out DIR] [--full]

--out   screenshot folder (default: a new temp dir, never inside the repo)
--full  also run every code x language x width (3x3x2, slow)
Exit code 1 if any check fails.
"""
import argparse
import os
import sys
import tempfile

from playwright.sync_api import sync_playwright

ap = argparse.ArgumentParser()
ap.add_argument('--base', default='http://localhost:5173')
ap.add_argument('--out', default=None)
ap.add_argument('--full', action='store_true')
args = ap.parse_args()

BASE = args.base.rstrip('/') + '/wedding4/index.html'
W3 = args.base.rstrip('/') + '/wedding3/index.html'
OUT = args.out or tempfile.mkdtemp(prefix='wedding4-e2e-')
os.makedirs(OUT, exist_ok=True)

SECTIONS = ['top', 'einladung', 'details', 'story', 'party', 'galerie', 'wunschliste', 'rsvp']
EVENTS = {
    'APERO': ['apero'],
    'HOCHZEIT': ['apero', 'hochzeit'],
    'FERIEN': ['apero', 'hochzeit', 'ferien'],
}
STICKERS = ['#details', '#galerie', '#story', '#rsvp', '#wunschliste']
HEIGHTS = {390: 844, 768: 1024, 1440: 900}
fails = []


def check(cond, msg):
    if not cond:
        fails.append(msg)
        print('FAIL', msg)


def new_page(browser, width, lang='de', reduced=False, height=None):
    ctx = browser.new_context(viewport={'width': width, 'height': height or HEIGHTS.get(width, 800)},
                              reduced_motion='reduce' if reduced else 'no-preference')
    ctx.add_init_script("try{localStorage.setItem('wedding:lang','%s')}catch(e){}" % lang)
    page = ctx.new_page()
    errs = []
    page.on('console', lambda m: errs.append('console.%s: %s' % (m.type, m.text)) if m.type == 'error' else None)
    page.on('pageerror', lambda e: errs.append('pageerror: %s' % e))
    return ctx, page, errs


def login(page, code):
    page.goto(BASE + '?g=' + code)
    page.wait_for_function("document.documentElement.classList.contains('authed')")
    page.wait_for_timeout(500)


STATE_JS = """() => ({
  ids: [...document.querySelectorAll('[data-nav]')].map(s => s.id),
  menu: [...document.querySelectorAll('.w4-menu__link')].map(a => [a.getAttribute('href'), a.textContent]),
  events: [...document.querySelectorAll('#details .event')].map(e => e.id),
  motion: document.documentElement.classList.contains('w4-motion'),
  dir: document.documentElement.dir,
  galleries: document.querySelectorAll('.wl-gallery__item').length / 4,
  rsvp: [...document.querySelectorAll('#rsvp-forms [data-event]')].map(e => e.getAttribute('data-event')),
  stickers: [...document.querySelectorAll('#collage a[href^="#"]')].map(a => a.getAttribute('href')),
  stickerTargets: [...document.querySelectorAll('#collage a[href^="#"]')].every(a => document.querySelector(a.getAttribute('href'))),
  untranslated: [...document.querySelectorAll('[data-i18n]')].filter(e => e.textContent === e.getAttribute('data-i18n')).map(e => e.getAttribute('data-i18n')),
  emptyText: [...document.querySelectorAll('[data-i18n], [data-c]')].filter(e => !e.textContent.trim()).map(e => e.getAttribute('data-i18n') || e.getAttribute('data-c')),
})"""

# the strip must rest inside the steel tray (below the slot, above the floor)
BOOTH_JS = """() => { const w = document.querySelector('.booth__well').getBoundingClientRect();
  const s = document.getElementById('boothStrip').getBoundingClientRect();
  return { dropping: document.getElementById('booth').classList.contains('is-dropping'),
           inside: s.top > w.top + 10 && s.bottom < w.bottom - 5 && s.left > w.left && s.right < w.right,
           strip: [Math.round(s.top), Math.round(s.bottom)], well: [Math.round(w.top), Math.round(w.bottom)] }; }"""

COLLAGE_JS = """() => { const c = document.getElementById('collage');
  return { isIn: c.classList.contains('is-in'),
           hidden: [...c.children].filter(e => +getComputedStyle(e).opacity < 0.99).map(e => e.className) }; }"""


def scroll_through(page, tag, shots=False):
    h = page.evaluate('innerHeight')
    y = 0
    i = 0
    while True:
        page.evaluate('y => window.scrollTo({ top: y, behavior: "instant" })', y)
        page.wait_for_timeout(260)
        s = page.evaluate("() => ({ sw: document.documentElement.scrollWidth, iw: innerWidth, max: document.documentElement.scrollHeight - innerHeight })")
        check(s['sw'] <= s['iw'], '%s: horizontal overflow at y=%d (%d > %d)' % (tag, y, s['sw'], s['iw']))
        if shots and i % 2 == 0:
            page.wait_for_timeout(1600)
            page.screenshot(path=os.path.join(OUT, '%s_%02d.png' % (tag, i)))
        i += 1
        if y >= s['max']:
            break
        y = min(s['max'], y + int(h * 0.7))
    page.wait_for_timeout(1800)
    left = page.evaluate("() => [...document.querySelectorAll('[data-drop]')].filter(e => getComputedStyle(e).opacity < 0.99).length")
    check(left == 0, '%s: %d elements not shown after scrolling' % (tag, left))
    c = page.evaluate(COLLAGE_JS)
    check(c['isIn'] and not c['hidden'], '%s: collage not complete %s' % (tag, c))


with sync_playwright() as p:
    browser = p.chromium.launch(channel='chrome')

    # ---- 1. sections / menu / intro / collage per code ------------------------
    combos = [(c, l, w) for c in EVENTS for l in ('de', 'fr', 'ar') for w in (390, 1440)] if args.full \
        else [('APERO', 'de', 390), ('FERIEN', 'ar', 390), ('HOCHZEIT', 'fr', 390), ('FERIEN', 'de', 1440), ('APERO', 'ar', 1440)]
    for code, lang, w in combos:
        tag = '%s_%s_%d' % (code, lang, w)
        ctx, page, errs = new_page(browser, w, lang)
        login(page, code)
        st = page.evaluate(STATE_JS)
        check(st['ids'] == SECTIONS, '%s: sections %s' % (tag, st['ids']))
        check([m[0] for m in st['menu']] == ['#' + x for x in SECTIONS], '%s: menu %s' % (tag, st['menu']))
        check(all(m[1] for m in st['menu']), '%s: empty menu label' % tag)
        check(st['events'] == EVENTS[code], '%s: events %s' % (tag, st['events']))
        check(st['motion'], '%s: motion off' % tag)
        check(st['dir'] == ('rtl' if lang == 'ar' else 'ltr'), '%s: dir %s' % (tag, st['dir']))
        check(st['galleries'] == len(EVENTS[code]), '%s: galleries %s' % (tag, st['galleries']))
        check(st['rsvp'] == EVENTS[code], '%s: rsvp forms %s' % (tag, st['rsvp']))
        check(st['stickers'] == STICKERS and st['stickerTargets'], '%s: stickers %s' % (tag, st['stickers']))
        check(not st['untranslated'], '%s: untranslated keys %s' % (tag, st['untranslated']))
        check(not st['emptyText'], '%s: empty texts %s' % (tag, st['emptyText']))
        # intro: the strip drops out of the slot and rests in the tray
        page.wait_for_timeout(3800)
        b = page.evaluate(BOOTH_JS)
        check(b['dropping'] and b['inside'], '%s: photo strip not in the tray %s' % (tag, b))
        page.screenshot(path=os.path.join(OUT, '%s_intro.png' % tag))
        # "Einladung öffnen" → collage
        page.click('#w4Open')
        page.wait_for_timeout(2600)
        top = page.evaluate("Math.round(document.getElementById('einladung').getBoundingClientRect().top)")
        check(-5 <= top < 120, '%s: open invitation, collage top %s' % (tag, top))
        page.screenshot(path=os.path.join(OUT, '%s_collage.png' % tag))
        scroll_through(page, tag, shots=(code == 'FERIEN'))
        check(not errs, '%s: errors %s' % (tag, errs))
        ctx.close()

    # ---- 2. record toggle (no song file: visual only, no JS error) -------------
    ctx, page, errs = new_page(browser, 390)
    login(page, 'FERIEN')
    page.evaluate("document.getElementById('einladung').scrollIntoView()")
    page.wait_for_timeout(1500)
    page.click('#w4Record')
    page.wait_for_timeout(600)
    r = page.evaluate("() => { const b = document.getElementById('w4Record'); return { p: b.getAttribute('aria-pressed'), cls: b.classList.contains('is-playing'), label: b.getAttribute('aria-label') }; }")
    check(r['p'] == 'true' and r['cls'] and r['label'] == 'Musik anhalten', 'record on: %s' % r)
    page.click('#w4Record')
    page.wait_for_timeout(300)
    r = page.evaluate("() => { const b = document.getElementById('w4Record'); return { p: b.getAttribute('aria-pressed'), cls: b.classList.contains('is-playing'), label: b.getAttribute('aria-label') }; }")
    check(r['p'] == 'false' and not r['cls'] and r['label'] == 'Musik abspielen', 'record off: %s' % r)
    # only the expected 404 of the missing audio/song.mp3 may show up
    check(not [e for e in errs if 'pageerror' in e or ('404' not in e and 'song.mp3' not in e)], 'record: errors %s' % errs)
    ctx.close()

    # ---- 3. menu is modal ------------------------------------------------
    ctx, page, errs = new_page(browser, 390)
    login(page, 'HOCHZEIT')
    page.click('#w4MenuBtn')
    page.wait_for_timeout(500)
    m = page.evaluate("""() => ({ exp: document.getElementById('w4MenuBtn').getAttribute('aria-expanded'),
        label: document.getElementById('w4MenuBtn').getAttribute('aria-label'),
        inert: ['#main', '.w4-foot'].map(s => document.querySelector(s).hasAttribute('inert')),
        overflow: getComputedStyle(document.documentElement).overflowY })""")
    check(m['exp'] == 'true' and m['inert'] == [True, True] and m['overflow'] == 'hidden', 'menu open: %s' % m)
    check(m['label'] == 'Menü schliessen', 'menu open label: %s' % m['label'])
    for k in range(12):
        page.keyboard.press('Tab')
        behind = page.evaluate("() => !!(document.activeElement && document.activeElement.closest('#main, .w4-foot'))")
        check(not behind, 'menu: Tab reached the page behind the menu (press %d)' % k)
    page.screenshot(path=os.path.join(OUT, 'menu_open.png'))
    page.click('.w4-menu__link[href="#party"]')
    page.wait_for_timeout(400)
    for _ in range(40):   # smooth scroll: wait until the position settles
        y0 = page.evaluate('scrollY')
        page.wait_for_timeout(150)
        if page.evaluate('scrollY') == y0:
            break
    m = page.evaluate("""() => ({ exp: document.getElementById('w4MenuBtn').getAttribute('aria-expanded'),
        inert: ['#main', '.w4-foot'].map(s => document.querySelector(s).hasAttribute('inert')),
        top: Math.round(document.getElementById('party').getBoundingClientRect().top) })""")
    check(m['exp'] == 'false' and m['inert'] == [False, False], 'menu closed: %s' % m)
    check(0 <= m['top'] < 120, 'menu: jump to party, top %s' % m['top'])
    check(not errs, 'menu: errors %s' % errs)
    ctx.close()

    # ---- 4. reduced motion: everything in place, no waiting states -----------
    ctx, page, errs = new_page(browser, 390, reduced=True)
    login(page, 'FERIEN')
    check(not page.evaluate("document.documentElement.classList.contains('w4-motion')"), 'reduced: motion on')
    b = page.evaluate(BOOTH_JS)
    check(b['inside'], 'reduced: strip not in the tray %s' % b)
    hidden = page.evaluate("() => [...document.querySelectorAll('[data-drop], #collage > *')].filter(e => +getComputedStyle(e).opacity < 0.99).length")
    check(hidden == 0, 'reduced: %d hidden' % hidden)
    page.screenshot(path=os.path.join(OUT, 'reduced_intro.png'))
    scroll_through(page, 'reduced')
    check(not errs, 'reduced: errors %s' % errs)
    ctx.close()

    # ---- 5. RSVP + reload, separation from wedding3 --------------------------
    ctx, page, errs = new_page(browser, 390)
    login(page, 'APERO')
    page.click('#rsvp-forms [data-event=apero] .wr-opt:has(input[value=yes])')
    page.click('#rsvp-forms [data-event=apero] button[type=submit]')
    page.wait_for_selector('.wl-dialog.open')
    page.screenshot(path=os.path.join(OUT, 'rsvp_mail.png'))
    page.click('.wl-dialog .js-close')
    page.wait_for_timeout(300)
    page.reload()
    page.wait_for_function("document.documentElement.classList.contains('authed')")
    page.wait_for_timeout(500)
    status = page.get_attribute('#rsvp-forms [data-event=apero] .wr-status', 'class') or ''
    check('wr-status--yes' in status, 'rsvp: status after reload %s' % status)
    keys = page.evaluate("() => Object.keys(localStorage).filter(k => k.includes(':rsvp:'))")
    check('wedding:wedding4:APERO:rsvp:apero' in keys, 'rsvp: keys %s' % keys)
    page.goto(W3 + '?g=APERO')
    page.wait_for_function("document.documentElement.classList.contains('authed')")
    page.wait_for_timeout(500)
    w3status = page.get_attribute('#rsvp-apero .wr-status', 'class') or ''
    check('wr-status--none' in w3status, 'separation: wedding3 status %s' % w3status)
    check(not [e for e in errs if 'pageerror' in e], 'rsvp: errors %s' % errs)
    ctx.close()

    browser.close()

print('screenshots: %s' % OUT)
print('FAILS: %d' % len(fails))
for f in fails[:80]:
    print(' -', f)
sys.exit(1 if fails else 0)
