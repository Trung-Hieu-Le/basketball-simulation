/*
 * Highlights the League / Cup / Region menu that matches the season being viewed.
 * Season pages set <main data-competition="league|cup|region">; the server only knows the path, not the season type.
 * Only paths under /seasons are handled (Statistics, Teams, ... keep their server-side highlight).
 */
(function () {
    'use strict';
    document.addEventListener('DOMContentLoaded', function () {
        var nav = document.querySelector('[data-nav-path]');
        if (!nav || (nav.getAttribute('data-nav-path') || '').indexOf('/seasons') !== 0) { return; }
        var main = document.querySelector('main[data-competition]');
        var section = main ? main.getAttribute('data-competition') : 'league';
        nav.querySelectorAll('a.nav-link[data-nav-section]').forEach(function (a) {
            a.classList.toggle('active', a.getAttribute('data-nav-section') === section);
        });
    });
})();
