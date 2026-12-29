/*
 * Reusable column sorting. Mark a table with data-sortable; clicking a <th> sorts by that column
 * (ascending, then descending on the next click) and clears the sort of every other column.
 *   - <th data-nosort>            : column is not sortable
 *   - <td data-sort-value="123">  : explicit sort key (otherwise the cell text is used)
 *   - a column is numeric when every non-empty cell parses as a number; empty cells ("", "-", "—") always go last
 * Only rows whose cell count equals the header's are sorted (placeholder rows such as "No teams yet" stay put).
 */
(function () {
    'use strict';
    var EMPTY = /^(|-|\u2014|\u2013)$/;

    function keyOf(cell) {
        var raw = cell.hasAttribute('data-sort-value') ? cell.getAttribute('data-sort-value') : cell.textContent;
        return raw.trim();
    }

    function sortBy(table, index, direction) {
        var body = table.tBodies[0];
        var width = table.tHead.rows[0].cells.length;
        var rows = Array.prototype.filter.call(body.rows, function (r) { return r.cells.length === width; });
        var keys = rows.map(function (r) { return keyOf(r.cells[index]); });
        var numeric = keys.every(function (k) { return EMPTY.test(k) || !isNaN(parseFloat(k.replace(',', '.'))) && isFinite(k.replace(',', '.')); });
        var items = rows.map(function (r, i) { return { row: r, key: keys[i], pos: i }; });
        items.sort(function (a, b) {
            var ea = EMPTY.test(a.key), eb = EMPTY.test(b.key);
            if (ea || eb) { return ea === eb ? a.pos - b.pos : (ea ? 1 : -1); }
            var c = numeric
                ? parseFloat(a.key.replace(',', '.')) - parseFloat(b.key.replace(',', '.'))
                : a.key.localeCompare(b.key, undefined, { sensitivity: 'base', numeric: true });
            return c !== 0 ? c * direction : a.pos - b.pos;
        });
        var anchor = rows.length ? rows[rows.length - 1].nextSibling : null;
        items.forEach(function (it) { body.insertBefore(it.row, anchor); });
    }

    function init(table) {
        var heads = Array.prototype.slice.call(table.tHead.rows[0].cells);
        heads.forEach(function (th, index) {
            if (th.hasAttribute('data-nosort') || !th.textContent.trim()) { return; }
            th.classList.add('is-sortable');
            th.tabIndex = 0;
            var run = function () {
                var direction = th.getAttribute('aria-sort') === 'ascending' ? -1 : 1;
                heads.forEach(function (h) { h.removeAttribute('aria-sort'); });
                th.setAttribute('aria-sort', direction === 1 ? 'ascending' : 'descending');
                sortBy(table, index, direction);
            };
            th.addEventListener('click', run);
            th.addEventListener('keydown', function (e) {
                if (e.key === 'Enter' || e.key === ' ') { e.preventDefault(); run(); }
            });
        });
    }

    document.addEventListener('DOMContentLoaded', function () {
        document.querySelectorAll('table[data-sortable]').forEach(init);
    });
})();
