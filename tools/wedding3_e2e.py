"""End-to-end check for the wedding3 scrollytelling prototype (Playwright, Chrome).

Usage (static server must be running: npx --yes serve bootstrap -l 5173):
    uv run --with playwright python tools/wedding3_e2e.py [--base URL] [--out DIR] [--full]

--out   screenshot folder (default: a new temp dir, never inside the repo)
--full  also run every code x language x width (3x3x3, slow)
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

BASE = args.base.rstrip('/') + '/wedding3/index.html'
EVERLY = args.base.rstrip('/') + '/wedding2/everly/index.html'
OUT = args.out or tempfile.mkdtemp(prefix='wedding3-e2e-')
os.makedirs(OUT, exist_ok=True)

EXPECT = {
    'APERO': ['top', 'story', 'apero', 'party', 'wunschliste'],
    'HOCHZEIT': ['top', 'story', 'apero', 'hochzeit', 'party', 'wunschliste'],
    'FERIEN': ['top', 'story', 'apero', 'hochzeit', 'ferien', 'party', 'wunschliste'],
}
HEIGHTS = {375: 740, 768: 1024, 1440: 900}
fails = []


def check(cond, msg):
    if not cond:
        fails.append(msg)
        print('FAIL', msg)


def new_page(browser, width, lang='de', reduced=False, block_gsap=False, height=None):
    ctx = browser.new_context(viewport={'width': width, 'height': height or HEIGHTS.get(width, 800)},
                              reduced_motion='reduce' if reduced else 'no-preference')
    ctx.add_init_script("try{localStorage.setItem('wedding:lang','%s')}catch(e){}" % lang)
    if block_gsap:
        ctx.route('**/vendor/gsap.min.js', lambda r: r.fulfill(status=404, body=''))
        ctx.route('**/vendor/ScrollTrigger.min.js', lambda r: r.fulfill(status=404, body=''))
    page = ctx.new_page()
    errs = []
    page.on('console', lambda m: errs.append('console.%s: %s' % (m.type, m.text)) if m.type == 'error' else None)
    page.on('pageerror', lambda e: errs.append('pageerror: %s' % e))
    return ctx, page, errs


def login(page, code):
    page.goto(BASE + '?g=' + code)
    page.wait_for_function("document.documentElement.classList.contains('authed')")
    page.wait_for_timeout(700)


STATE_JS = """() => {
  const chs = [...document.querySelectorAll('[data-chapter]')];
  return {
    ids: chs.map(c => c.id),
    nums: chs.map(c => [...c.querySelectorAll('[data-ch-num]')].map(e => e.textContent)),
    total: document.querySelector('[data-ch-total]').textContent,
    menu: [...document.querySelectorAll('.w3-menu__link')].map(a => [a.getAttribute('href'), a.querySelector('.w3-menu__num').textContent, a.querySelector('.w3-menu__name').textContent]),
    motion: document.documentElement.classList.contains('w3-motion'),
    pin: document.documentElement.classList.contains('w3-pin'),
    dir: document.documentElement.dir,
    pins: document.querySelectorAll('.pin-spacer').length,
    counts: [...document.querySelectorAll('[data-count]')].map(e => [e.getAttribute('data-count'), e.textContent]),
  };
}"""

ACTIVE_JS = """() => {
  const chs = [...document.querySelectorAll('[data-chapter]')];
  const line = innerHeight * 0.4; let idx = 0;
  chs.forEach((c, i) => { if (c.getBoundingClientRect().top <= line) idx = i; });
  const max = document.documentElement.scrollHeight - innerHeight;
  if (max > 0 && scrollY >= max - 2) idx = chs.length - 1;
  return { exp: String(idx + 1).padStart(3, '0'), cur: document.querySelector('[data-ch-current]').textContent,
           sw: document.documentElement.scrollWidth, iw: innerWidth, max };
}"""

HIDDEN_JS = """() => [...document.querySelectorAll('.rv, .story-step, .story-step__text')]
  .filter(e => getComputedStyle(e).visibility === 'hidden').length"""


def check_numbering(page, tag, exp):
    st = page.evaluate(STATE_JS)
    check(st['ids'] == exp, '%s: chapters %s' % (tag, st['ids']))
    for i, ns in enumerate(st['nums']):
        check(ns and all(n == str(i + 1).zfill(3) for n in ns), '%s: chapter %d numbers %s' % (tag, i, ns))
    check(st['total'] == str(len(exp)).zfill(3), '%s: total %s' % (tag, st['total']))
    check([m[0] for m in st['menu']] == ['#' + x for x in exp], '%s: menu %s' % (tag, st['menu']))
    check([m[1] for m in st['menu']] == [str(i + 1).zfill(3) for i in range(len(exp))], '%s: menu numbers' % tag)
    check(all(m[2] for m in st['menu']), '%s: empty menu label' % tag)
    return st


def story_overlap(page, tag):
    t = page.evaluate("() => { const t = ScrollTrigger.getAll().find(t => t.pin); return [t.start, t.end]; }")
    for k in range(0, 41):
        page.evaluate('y => window.scrollTo(0, y)', t[0] + (t[1] - t[0]) * k / 40)
        page.wait_for_timeout(40)
        r = page.evaluate("""() => { const steps = [...document.querySelectorAll('.story-step')];
            const vis = steps.map(s => (+getComputedStyle(s).opacity) * (+getComputedStyle(s.querySelector('.story-step__text')).opacity));
            return { n: vis.filter(o => o > 0.04).length,
                     clickable: steps.filter(s => getComputedStyle(s).pointerEvents !== 'none').length,
                     top: document.querySelector('[data-story]').getBoundingClientRect().top }; }""")
        check(r['n'] <= 1, '%s: %d story texts visible at once (k=%d)' % (tag, r['n'], k))
        check(r['clickable'] == 1, '%s: %d story steps take clicks (k=%d)' % (tag, r['clickable'], k))
        if 0 < k < 40:
            check(abs(r['top']) < 2, '%s: stage not pinned (top=%s, k=%d)' % (tag, r['top'], k))


def scroll_through(page, tag, shots=False):
    h = page.evaluate('innerHeight')
    y = 0
    i = 0
    while True:
        page.evaluate('y => window.scrollTo(0, y)', y)
        page.wait_for_timeout(140)
        s = page.evaluate(ACTIVE_JS)
        check(s['sw'] <= s['iw'], '%s: horizontal overflow at y=%d (%d > %d)' % (tag, y, s['sw'], s['iw']))
        check(s['exp'] == s['cur'], '%s: active chapter %s != expected %s at y=%d' % (tag, s['cur'], s['exp'], y))
        if shots and i % 3 == 0:
            page.screenshot(path=os.path.join(OUT, '%s_%02d.png' % (tag, i)))
        i += 1
        if y >= s['max']:
            break
        y = min(s['max'], y + int(h * 0.6))
    page.wait_for_timeout(1200)
    if page.evaluate("document.documentElement.classList.contains('w3-pin')"):
        story_overlap(page, tag)
    hidden = page.evaluate("() => [...document.querySelectorAll('.rv')].filter(e => getComputedStyle(e).opacity < 0.99).length")
    check(hidden == 0, '%s: %d .rv still transparent after scrolling' % (tag, hidden))
    check(page.evaluate(HIDDEN_JS) == 0, '%s: elements with visibility:hidden' % tag)
    bad = page.evaluate("() => [...document.querySelectorAll('[data-count]')].filter(e => parseInt(e.textContent,10) !== parseInt(e.getAttribute('data-count'),10)).length")
    check(bad == 0, '%s: %d counters not at end value' % (tag, bad))


with sync_playwright() as p:
    browser = p.chromium.launch(channel='chrome')

    # ---- 1. numbering / menu / progress per code (APERO = no gaps) ---------
    combos = [(c, l, w) for c in EXPECT for l in ('de', 'fr', 'ar') for w in (375, 768, 1440)] if args.full \
        else [('APERO', 'de', 375), ('FERIEN', 'ar', 375), ('FERIEN', 'de', 1440)]
    for code, lang, w in combos:
        tag = '%s_%s_%d' % (code, lang, w)
        ctx, page, errs = new_page(browser, w, lang)
        login(page, code)
        st = check_numbering(page, tag, EXPECT[code])
        check(st['motion'] and st['pin'] and st['pins'] == 1, '%s: motion=%s pin=%s pins=%s' % (tag, st['motion'], st['pin'], st['pins']))
        check(st['dir'] == ('rtl' if lang == 'ar' else 'ltr'), '%s: dir %s' % (tag, st['dir']))
        check(page.get_attribute('.w3-progress', 'aria-hidden') == 'true' and page.get_attribute('.w3-progress', 'role') is None,
              '%s: progress bar not decorative' % tag)
        scroll_through(page, tag, shots=(code == 'FERIEN'))
        check(not errs, '%s: errors %s' % (tag, errs))
        ctx.close()

    # ---- 2. menu is modal ------------------------------------------------
    ctx, page, errs = new_page(browser, 375)
    login(page, 'HOCHZEIT')
    page.click('#w3MenuBtn')
    page.wait_for_timeout(500)
    m = page.evaluate("""() => ({ exp: document.getElementById('w3MenuBtn').getAttribute('aria-expanded'),
        label: document.getElementById('w3MenuBtn').getAttribute('aria-label'),
        inert: ['#main', '.w3-foot'].map(s => document.querySelector(s).hasAttribute('inert')),
        overflow: getComputedStyle(document.documentElement).overflowY })""")
    check(m['exp'] == 'true' and m['inert'] == [True, True] and m['overflow'] == 'hidden', 'menu open: %s' % m)
    check(m['label'] == 'Menü schliessen', 'menu open label: %s' % m['label'])
    for k in range(12):
        page.keyboard.press('Tab')
        behind = page.evaluate("() => !!(document.activeElement && document.activeElement.closest('#main, .w3-foot'))")
        check(not behind, 'menu: Tab reached the page behind the menu (press %d)' % k)
    page.screenshot(path=os.path.join(OUT, 'menu_open.png'))
    page.click('.w3-menu__link[href="#party"]')
    page.wait_for_timeout(700)
    s = page.evaluate(ACTIVE_JS)
    check(s['cur'] == '005', 'menu: after jump to party current %s' % s['cur'])
    m = page.evaluate("""() => ({ exp: document.getElementById('w3MenuBtn').getAttribute('aria-expanded'),
        inert: ['#main', '.w3-foot'].map(s => document.querySelector(s).hasAttribute('inert')),
        overflow: getComputedStyle(document.documentElement).overflowY })""")
    check(m['exp'] == 'false' and m['inert'] == [False, False] and m['overflow'] != 'hidden', 'menu closed: %s' % m)
    check(not errs, 'menu: errors %s' % errs)
    ctx.close()

    # ---- 3. reduced motion -------------------------------------------------
    ctx, page, errs = new_page(browser, 375, reduced=True)
    login(page, 'FERIEN')
    st = page.evaluate(STATE_JS)
    check(not st['motion'] and not st['pin'] and st['pins'] == 0, 'reduced: motion=%s pins=%s' % (st['motion'], st['pins']))
    check(all(int(a) == int(b) for a, b in st['counts']), 'reduced: counts %s' % st['counts'])
    hidden = page.evaluate("() => [...document.querySelectorAll('.rv, .story-step')].filter(e => getComputedStyle(e).opacity < 0.99 || getComputedStyle(e).visibility === 'hidden').length")
    check(hidden == 0, 'reduced: hidden %d' % hidden)
    scroll_through(page, 'reduced')
    check(not errs, 'reduced: errors %s' % errs)
    ctx.close()

    # ---- 4. GSAP blocked -----------------------------------------------------
    ctx, page, errs = new_page(browser, 375, block_gsap=True)
    login(page, 'FERIEN')
    st = page.evaluate(STATE_JS)
    check(not st['motion'] and st['pins'] == 0, 'nogsap: motion=%s pins=%s' % (st['motion'], st['pins']))
    check(page.evaluate('typeof window.gsap') == 'undefined', 'nogsap: gsap defined')
    check(all(int(a) == int(b) for a, b in st['counts']), 'nogsap: counts %s' % st['counts'])
    check(not [e for e in errs if 'pageerror' in e], 'nogsap: js errors %s' % errs)
    check(all('404' in e for e in errs), 'nogsap: unexpected console errors %s' % errs)
    scroll_through(page, 'nogsap')
    ctx.close()

    # ---- 5. short viewport (landscape phone): no pin, other motion on -------
    ctx, page, errs = new_page(browser, 740, height=375)
    login(page, 'FERIEN')
    st = page.evaluate(STATE_JS)
    check(st['motion'] and not st['pin'] and st['pins'] == 0, 'short: motion=%s pin=%s pins=%s' % (st['motion'], st['pin'], st['pins']))
    scroll_through(page, 'short')
    check(not errs, 'short: errors %s' % errs)
    ctx.close()

    # ---- 6. crossing 992px does not replay/reset motion -----------------------
    ctx, page, errs = new_page(browser, 1200)
    login(page, 'FERIEN')
    page.evaluate("() => window.scrollTo(0, document.documentElement.scrollHeight)")
    page.wait_for_timeout(2200)
    page.set_viewport_size({'width': 900, 'height': 900})
    page.wait_for_timeout(600)
    bad = page.evaluate("() => [...document.querySelectorAll('[data-count]')].filter(e => parseInt(e.textContent,10) !== parseInt(e.getAttribute('data-count'),10)).length")
    check(bad == 0, 'resize 992: %d counters reset' % bad)
    check(not errs, 'resize: errors %s' % errs)
    ctx.close()

    # ---- 7. RSVP + reload, separation from Everly -------------------------
    ctx, page, errs = new_page(browser, 375)
    login(page, 'APERO')
    page.click('#rsvp-apero .wr-opt:has(input[value=yes])')
    page.click('#rsvp-apero button[type=submit]')
    page.wait_for_selector('.wl-dialog.open')
    page.click('.wl-dialog .js-close')
    page.wait_for_timeout(400)
    page.reload()
    page.wait_for_function("document.documentElement.classList.contains('authed')")
    page.wait_for_timeout(600)
    status = page.get_attribute('#rsvp-apero .wr-status', 'class') or ''
    check('wr-status--yes' in status, 'rsvp: status after reload %s' % status)
    keys = page.evaluate("() => Object.keys(localStorage).filter(k => k.includes(':rsvp:'))")
    check('wedding:wedding3:APERO:rsvp:apero' in keys, 'rsvp: keys %s' % keys)
    info = page.evaluate("""() => { const t = ScrollTrigger.getAll().find(t => t.pin);
        const spacer = document.querySelector('.pin-spacer');
        return { start: t.start, spacerTop: spacer.getBoundingClientRect().top + scrollY }; }""")
    check(abs(info['start'] - info['spacerTop']) < 3, 'rsvp: pin start mismatch %s' % info)
    w3sections = page.evaluate("() => ['apero','hochzeit','ferien','wunschliste'].filter(id => document.getElementById(id))")
    page.goto(EVERLY + '?g=APERO')
    page.wait_for_function("document.documentElement.classList.contains('authed')")
    page.wait_for_timeout(500)
    ev = page.evaluate("() => ({ apero: !!document.getElementById('apero'), hochzeit: !!document.getElementById('details'), ferien: !!document.getElementById('ferien'), wunschliste: !!document.getElementById('registry'), status: (document.querySelector('#rsvp-apero .wr-status')||{}).className })")
    evsections = [k for k in ['apero', 'hochzeit', 'ferien', 'wunschliste'] if ev[k]]
    check(evsections == w3sections, 'separation: sections w3 %s vs everly %s' % (w3sections, evsections))
    check('wr-status--none' in (ev['status'] or ''), 'separation: everly status %s' % ev['status'])
    check(not [e for e in errs if 'pageerror' in e], 'rsvp: errors %s' % errs)
    ctx.close()

    browser.close()

print('screenshots: %s' % OUT)
print('FAILS: %d' % len(fails))
for f in fails[:80]:
    print(' -', f)
sys.exit(1 if fails else 0)
