/* Hover preview of a played game. Any element with data-preview-url shows the HTML fragment behind that URL in a
   floating box while the pointer is over it. Fragments are cached per URL, so each game is replayed at most once. */
(function () {
    const cache = new Map();
    let box = null, timer = null, current = null;

    function ensureBox() {
        if (!box) {
            box = document.createElement('div');
            box.className = 'bb-preview';
            box.setAttribute('role', 'tooltip');
            document.body.appendChild(box);
        }
        return box;
    }

    function place(el) {
        const r = el.getBoundingClientRect();
        const b = ensureBox();
        b.style.left = Math.max(8, Math.min(window.innerWidth - b.offsetWidth - 8, r.left + window.scrollX)) + 'px';
        const below = r.bottom + window.scrollY + 6;
        const fits = r.bottom + b.offsetHeight + 12 < window.innerHeight;
        b.style.top = (fits ? below : Math.max(8, r.top + window.scrollY - b.offsetHeight - 6)) + 'px';
    }

    async function show(el) {
        const url = el.dataset.previewUrl;
        current = url;
        let html = cache.get(url);
        if (html === undefined) {
            try {
                const res = await fetch(url, { headers: { 'X-Requested-With': 'fetch' } });
                html = res.ok ? await res.text() : '<div class="text-muted small">Preview unavailable.</div>';
                if (res.ok) { cache.set(url, html); }
            } catch (e) {
                html = '<div class="text-muted small">Preview unavailable.</div>';
            }
        }
        if (current !== url) { return; }
        const b = ensureBox();
        b.innerHTML = html;
        b.style.display = 'block';
        place(el);
    }

    function hide() {
        current = null;
        clearTimeout(timer);
        if (box) { box.style.display = 'none'; }
    }

    document.addEventListener('mouseover', function (e) {
        const el = e.target.closest('[data-preview-url]');
        if (!el) { return; }
        clearTimeout(timer);
        timer = setTimeout(() => show(el), 150);
    });
    document.addEventListener('mouseout', function (e) {
        const el = e.target.closest('[data-preview-url]');
        // moving between children of the same card is not leaving it
        if (el && !(e.relatedTarget && el.contains(e.relatedTarget))) { hide(); }
    });
    document.addEventListener('scroll', hide, { passive: true });
})();
