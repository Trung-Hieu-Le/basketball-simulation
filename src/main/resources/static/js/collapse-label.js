/*
 * Reusable Show/Hide label for Bootstrap collapse buttons:
 *   <button data-bs-toggle="collapse" data-bs-target="#x" data-label-show="Show Play-In" data-label-hide="Hide Play-In">
 * The button text follows the collapse state (initial state is read from aria-expanded).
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
            apply(btn, target.classList.contains('show'));
            target.addEventListener('shown.bs.collapse', function (e) { if (e.target === target) { apply(btn, true); } });
            target.addEventListener('hidden.bs.collapse', function (e) { if (e.target === target) { apply(btn, false); } });
        });
    });
})();
