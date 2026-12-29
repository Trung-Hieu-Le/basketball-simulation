/*
 * Reusable Show/Hide label for Bootstrap collapse buttons:
 *   <button data-bs-toggle="collapse" data-bs-target="#x" data-label-show="Show Play-In" data-label-hide="Hide Play-In">
 * The button text follows the collapse state (initial state is read from aria-expanded).
 * Optional data-collapse-store="key": the open/closed choice survives page reloads (e.g. Previous/Next links) via sessionStorage.
 */
(function () {
    'use strict';
    function apply(btn, open) {
        btn.setAttribute('aria-expanded', open ? 'true' : 'false');
        btn.textContent = open ? btn.getAttribute('data-label-hide') : btn.getAttribute('data-label-show');
    }
    document.addEventListener('DOMContentLoaded', function () {
        document.querySelectorAll('[data-label-show][data-label-hide][data-bs-target]').forEach(function (btn) {
            var target = document.querySelector(btn.getAttribute('data-bs-target'));
            if (!target) { return; }
            var key = btn.getAttribute('data-collapse-store');
            var saved = null;
            if (key) {
                try { saved = sessionStorage.getItem('collapse:' + key); } catch (err) { /* storage blocked: no memory */ }
            }
            if (saved === 'closed') { target.classList.remove('show'); }
            apply(btn, target.classList.contains('show'));
            function remember(open) {
                if (!key) { return; }
                try { sessionStorage.setItem('collapse:' + key, open ? 'open' : 'closed'); } catch (err) { /* ignore */ }
            }
            target.addEventListener('shown.bs.collapse', function (e) { if (e.target === target) { apply(btn, true); remember(true); } });
            target.addEventListener('hidden.bs.collapse', function (e) { if (e.target === target) { apply(btn, false); remember(false); } });
        });
    });
})();
