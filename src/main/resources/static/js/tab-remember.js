/*
 * Remembers the active Bootstrap tab across reloads (e.g. after a "Play" button posts and redirects back).
 *   <ul data-tab-store="region-12"> ... <button data-bs-toggle="tab" data-bs-target="#x"> ... </ul>
 * The last shown tab target is kept in sessionStorage under the data-tab-store key.
 */
(function () {
    'use strict';
    document.addEventListener('DOMContentLoaded', function () {
        document.querySelectorAll('[data-tab-store]').forEach(function (list) {
            var key = 'tab:' + list.getAttribute('data-tab-store');
            var saved = null;
            try { saved = sessionStorage.getItem(key); } catch (e) { /* storage blocked: no memory */ }
            if (saved) {
                var btn = list.querySelector('[data-bs-target="' + saved + '"]');
                if (btn && window.bootstrap) { window.bootstrap.Tab.getOrCreateInstance(btn).show(); }
            }
            list.addEventListener('shown.bs.tab', function (e) {
                try { sessionStorage.setItem(key, e.target.getAttribute('data-bs-target')); } catch (err) { /* ignore */ }
            });
        });
    });
})();
