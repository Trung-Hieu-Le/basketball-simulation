/* Team picker (rivalry / guild forms): chips dock, name filter, region pills, rating sort, badge cards.
   Markup comes from the teamPicker fragment in layout.html. Call window.initPickers(root) after inserting HTML. */
(function () {
    function init(picker) {
        if (picker.dataset.ready) { return; }
        picker.dataset.ready = '1';
        const grid = picker.querySelector('.pp-team-grid');
        const cards = Array.from(grid.querySelectorAll('.pp-team-card'));
        const chips = picker.querySelector('.pp-dock-chips');
        const count = picker.querySelector('.pp-count');
        const hint = picker.querySelector('.pp-hint');
        const pills = picker.querySelector('.pp-pills');
        const sortBtn = picker.querySelector('.pp-sort-btn');
        let region = 'all', query = '', desc = true;
        const box = c => c.querySelector('input');
        const rating = c => parseFloat(c.dataset.rating);

        function refresh() {
            const checked = cards.filter(c => box(c).checked);
            count.textContent = checked.length + ' selected';
            count.className = 'pp-mono-pill pp-count ' + (checked.length >= 2 ? 'ok' : 'warn');
            hint.textContent = checked.length ? '' : 'Tick teams below.';
            chips.innerHTML = '';
            checked.forEach(function (c) {
                const chip = document.createElement('span');
                chip.className = 'pp-team-chip';
                const dot = document.createElement('span');
                dot.className = 'pp-cdot'; dot.style.background = c.dataset.color;
                const name = document.createElement('span'); name.textContent = c.dataset.label;
                const x = document.createElement('button');
                x.type = 'button'; x.textContent = '×'; x.setAttribute('aria-label', 'Remove ' + c.dataset.label);
                x.addEventListener('click', function () { box(c).checked = false; refresh(); });
                chip.append(dot, name, x);
                chips.appendChild(chip);
            });
        }
        function filter() {
            cards.forEach(function (c) {
                const ok = (region === 'all' || c.dataset.region === region) && (!query || c.dataset.name.indexOf(query) >= 0);
                c.classList.toggle('d-none', !ok);
            });
        }
        function order() {
            cards.slice().sort((a, b) => desc ? rating(b) - rating(a) : rating(a) - rating(b)).forEach(c => grid.appendChild(c));
        }
        // region pills built from the cards
        const seen = new Map();
        cards.forEach(c => { if (!seen.has(c.dataset.region)) { seen.set(c.dataset.region, c.dataset.regionLabel); } });
        const all = [['all', 'All']].concat(Array.from(seen.entries()));
        all.forEach(function (e, i) {
            const b = document.createElement('button');
            b.type = 'button'; b.className = 'pp-pill' + (i === 0 ? ' active' : ''); b.dataset.region = e[0]; b.textContent = e[1];
            b.addEventListener('click', function () {
                pills.querySelectorAll('.pp-pill').forEach(x => x.classList.remove('active'));
                b.classList.add('active'); region = e[0]; filter();
            });
            pills.appendChild(b);
        });
        picker.querySelector('.pp-search').addEventListener('input', e => { query = e.target.value.trim().toLowerCase(); filter(); });
        sortBtn.addEventListener('click', function () { desc = !desc; sortBtn.textContent = desc ? 'OVR ↓' : 'OVR ↑'; order(); });
        picker.querySelector('.pp-clear').addEventListener('click', function () { cards.forEach(c => box(c).checked = false); refresh(); });
        grid.addEventListener('change', refresh);
        order(); refresh();
    }
    window.initPickers = function (root) { (root || document).querySelectorAll('.pp-picker').forEach(init); };
    document.addEventListener('DOMContentLoaded', function () { window.initPickers(document); });
})();
