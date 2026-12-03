// BookList — small progressive enhancements. Every page works without JavaScript.
(function () {
    'use strict';
    document.documentElement.classList.add('js');

    document.addEventListener('DOMContentLoaded', function () {
        setupCoverFallbacks(document);
        setupAlerts();
        setupConfirmations();
        setupTabs();
        setupSearch();
        setupAddForm();
        setupWishlistOrder();
        setupThemePreview();
    });

    // "Zmień wygląd": the page shows the chosen theme right away, before it is saved.
    function setupThemePreview() {
        document.querySelectorAll('input[name="theme"]').forEach(function (radio) {
            radio.addEventListener('change', function () {
                document.body.dataset.theme = radio.value.toLowerCase();
            });
        });
    }

    // Broken or missing cover images fall back to the default cover.
    function setupCoverFallbacks(root) {
        root.querySelectorAll('img[data-fallback]').forEach(function (img) {
            var useFallback = function () {
                if (img.getAttribute('src') !== img.dataset.fallback) {
                    img.src = img.dataset.fallback;
                }
            };
            img.addEventListener('error', useFallback);
            if (img.complete && img.naturalWidth === 0 && img.getAttribute('src')) {
                useFallback();
            }
        });
    }

    // Close buttons on alerts, success alerts hide themselves after a few seconds.
    function setupAlerts() {
        document.querySelectorAll('.alert').forEach(function (alert) {
            var hide = function () {
                alert.classList.add('is-hiding');
                setTimeout(function () { alert.remove(); }, 300);
            };
            var close = alert.querySelector('.alert-close');
            if (close) close.addEventListener('click', hide);
            if (alert.dataset.dismissAfter) setTimeout(hide, Number(alert.dataset.dismissAfter));
        });
    }

    // Forms with data-confirm ask before submitting (used for deleting books).
    function setupConfirmations() {
        document.querySelectorAll('form[data-confirm]').forEach(function (form) {
            form.addEventListener('submit', function (event) {
                if (!window.confirm(form.dataset.confirm)) event.preventDefault();
            });
        });
    }

    // Tabs switch between the collection and the wishlist; the URL hash remembers the choice.
    function setupTabs() {
        // The tab links live in the main menu on every page; they switch shelves only on the library page.
        var tabs = document.querySelectorAll('[data-tab]');
        var panels = document.querySelectorAll('[data-panel]');
        if (!tabs.length || !panels.length) return;

        var show = function (name) {
            tabs.forEach(function (tab) {
                var active = tab.dataset.tab === name;
                tab.classList.toggle('is-active', active);
                tab.setAttribute('aria-current', active ? 'page' : 'false');
            });
            panels.forEach(function (panel) { panel.hidden = panel.dataset.panel !== name; });
        };

        var fromHash = function () {
            var name = location.hash.replace('#', '');
            return document.querySelector('[data-panel="' + name + '"]') ? name : tabs[0].dataset.tab;
        };

        tabs.forEach(function (tab) {
            tab.addEventListener('click', function (event) {
                event.preventDefault();
                history.replaceState(null, '', '#' + tab.dataset.tab);
                show(tab.dataset.tab);
                filter();
            });
        });
        window.addEventListener('hashchange', function () { show(fromHash()); });
        show(fromHash());
    }

    // Search filters the books in the visible tab by title and author.
    var searchInput;
    function setupSearch() {
        searchInput = document.getElementById('book-search');
        if (!searchInput) return;
        searchInput.addEventListener('input', filter);
        document.addEventListener('keydown', function (event) {
            if (event.key === '/' && document.activeElement.tagName !== 'INPUT') {
                event.preventDefault();
                searchInput.focus();
            }
        });
    }

    function filter() {
        if (!searchInput) return;
        var query = searchInput.value.trim().toLowerCase();
        var visible = 0;
        document.querySelectorAll('[data-panel]').forEach(function (panel) {
            var cards = panel.querySelectorAll('.book-card');
            cards.forEach(function (card) {
                var match = !query || card.dataset.search.indexOf(query) !== -1;
                card.hidden = !match;
                if (match && !panel.hidden) visible++;
            });
        });
        var noResults = document.getElementById('no-results');
        if (noResults) noResults.hidden = !query || visible > 0;
    }

    // Add-book form: live preview and a loading state while the cover is looked up.
    function setupAddForm() {
        var linkForm = document.querySelector('.link-form');
        if (linkForm) {
            linkForm.addEventListener('submit', function () {
                var button = linkForm.querySelector('button[type="submit"]');
                button.textContent = button.dataset.loadingText;
                button.disabled = true;
            });
        }

        var form = document.getElementById('add-book-form');
        if (!form) return;

        var bindText = function (inputSelector, targetId) {
            var input = form.querySelector(inputSelector);
            var target = document.getElementById(targetId);
            var update = function () { target.textContent = input.value.trim() || target.dataset.empty; };
            input.addEventListener('input', update);
            update();
        };
        bindText('[data-preview="title"]', 'preview-title');
        bindText('[data-preview="author"]', 'preview-author');

        var coverInput = form.querySelector('[data-preview="cover"]');
        var coverImg = document.getElementById('preview-cover');
        var updateCover = function () {
            var url = coverInput.value.trim();
            coverImg.src = /^https?:\/\//i.test(url) ? url : coverImg.dataset.default;
        };
        coverInput.addEventListener('input', updateCover);
        updateCover();

        form.addEventListener('submit', function () {
            var button = form.querySelector('button[type="submit"]');
            if (!coverInput.value.trim() && button.dataset.loadingText) {
                button.textContent = button.dataset.loadingText;
            }
            button.disabled = true;
        });
    }

    // Wishlist order: arrow buttons and drag and drop move the cards and save the new order
    // without reloading. Without JavaScript the arrow buttons are normal forms.
    function setupWishlistOrder() {
        var grid = document.querySelector('[data-sortable]');
        if (!grid) return;
        var headerMeta = document.querySelector('meta[name="csrf-header"]');
        var tokenMeta = document.querySelector('meta[name="csrf-token"]');

        var cards = function () { return Array.prototype.slice.call(grid.querySelectorAll('.book-card')); };
        var orderOf = function () { return cards().map(function (card) { return card.dataset.id; }).join(','); };

        var refresh = function () {
            var all = cards();
            all.forEach(function (card, index) {
                var rank = card.querySelector('.badge-rank');
                if (rank) rank.textContent = index + 1;
                var up = card.querySelector('[data-move="-1"] button');
                var down = card.querySelector('[data-move="1"] button');
                if (up) up.disabled = index === 0;
                if (down) down.disabled = index === all.length - 1;
            });
        };

        var showError = function () {
            if (document.querySelector('.order-status')) return;
            var alert = document.createElement('div');
            alert.className = 'alert alert-error order-status';
            alert.setAttribute('role', 'alert');
            alert.textContent = 'Nie udało się zapisać kolejności. Odśwież stronę i spróbuj jeszcze raz.';
            document.body.appendChild(alert);
            setTimeout(function () { alert.remove(); }, 6000);
        };

        var save = function () {
            var headers = { 'Content-Type': 'application/json' };
            if (headerMeta && tokenMeta) headers[headerMeta.content] = tokenMeta.content;
            fetch(grid.dataset.orderUrl, {
                method: 'POST',
                headers: headers,
                credentials: 'same-origin',
                body: JSON.stringify(cards().map(function (card) { return Number(card.dataset.id); }))
            }).then(function (response) {
                if (!response.ok) showError();
            }).catch(showError);
        };

        var highlight = function (card) {
            card.classList.remove('is-moved');
            void card.offsetWidth; // restart the animation
            card.classList.add('is-moved');
        };

        // Arrows
        grid.querySelectorAll('form[data-move]').forEach(function (form) {
            form.addEventListener('submit', function (event) {
                event.preventDefault();
                var card = form.closest('.book-card');
                if (form.dataset.move === '-1' && card.previousElementSibling) {
                    grid.insertBefore(card, card.previousElementSibling);
                } else if (form.dataset.move === '1' && card.nextElementSibling) {
                    grid.insertBefore(card.nextElementSibling, card);
                } else {
                    return;
                }
                refresh();
                highlight(card);
                save();
                var button = form.querySelector('button');
                if (button.disabled) {
                    var other = card.querySelector('form[data-move]:not([data-move="' + form.dataset.move + '"]) button');
                    if (other) other.focus();
                } else {
                    button.focus();
                }
                card.scrollIntoView({ block: 'nearest', behavior: 'smooth' });
            });
        });

        // Drag and drop (mouse)
        var dragged = null;
        var before = '';
        grid.addEventListener('dragstart', function (event) {
            dragged = event.target.closest('.book-card');
            if (!dragged) return;
            before = orderOf();
            event.dataTransfer.effectAllowed = 'move';
            event.dataTransfer.setData('text/plain', dragged.dataset.id);
            setTimeout(function () { if (dragged) dragged.classList.add('is-dragging'); }, 0);
        });
        grid.addEventListener('dragover', function (event) {
            if (!dragged) return;
            event.preventDefault();
            var target = event.target.closest('.book-card');
            if (!target || target === dragged) return;
            var rect = target.getBoundingClientRect();
            var after = event.clientX > rect.left + rect.width / 2;
            grid.insertBefore(dragged, after ? target.nextElementSibling : target);
        });
        grid.addEventListener('drop', function (event) { event.preventDefault(); });
        grid.addEventListener('dragend', function () {
            if (!dragged) return;
            dragged.classList.remove('is-dragging');
            var card = dragged;
            dragged = null;
            if (orderOf() !== before) {
                refresh();
                highlight(card);
                save();
            }
        });
    }
})();
