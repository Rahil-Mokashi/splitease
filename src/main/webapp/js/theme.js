/* Light / dark theme: follows the system until the user picks one, then remembers it. */
(function () {
    'use strict';
    var KEY = 'splitease-theme', root = document.documentElement;
    var system = window.matchMedia('(prefers-color-scheme: dark)');

    function saved() { try { return localStorage.getItem(KEY); } catch (e) { return null; } }

    function apply() {
        var dark = saved() ? saved() === 'dark' : system.matches;
        root.setAttribute('data-theme', dark ? 'dark' : 'light');
        var btn = document.getElementById('themeBtn');
        if (btn) { btn.setAttribute('aria-pressed', String(dark)); }
    }

    apply();
    system.addEventListener('change', apply);
    document.addEventListener('DOMContentLoaded', function () {
        apply();
        document.getElementById('themeBtn').addEventListener('click', function () {
            var next = root.getAttribute('data-theme') === 'dark' ? 'light' : 'dark';
            try { localStorage.setItem(KEY, next); } catch (e) { /* private mode: lasts for this page only */ }
            root.setAttribute('data-theme', next);
            this.setAttribute('aria-pressed', String(next === 'dark'));
        });
        // The address after # belongs to the router, so the skip link moves focus itself
        document.getElementById('skipLink').addEventListener('click', function (e) {
            e.preventDefault();
            document.getElementById('main').focus();
        });
    });
})();
