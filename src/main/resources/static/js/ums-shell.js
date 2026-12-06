/* UMS shell (loaded on every page by main.html): today's date in the top bar, the active menu entry (sidebar,
   top menu or the user menu under My Profile), the module sections of the user menu, and the top menu's "More". */
(function () {
    'use strict';

    // "04 Dec 2026, Fri" in the browser's time zone (the server-rendered text is only a fallback)
    var today = document.getElementById('ums-today');
    if (today) {
        var d = new Date();
        today.textContent = d.toLocaleDateString('en-GB', { day: '2-digit', month: 'short', year: 'numeric' }) +
            ', ' + d.toLocaleDateString('en-GB', { weekday: 'short' });
    }

    // ------------------------------------------------------------ user menu: module sections under My Profile
    // A section opens and closes in place. The click must not reach Bootstrap, which would close the dropdown.
    function setSection(section, open, animate) {
        var head = section.querySelector('.ums-pm-head');
        var links = section.querySelector('.ums-pm-links');
        if (head) {
            head.setAttribute('aria-expanded', open ? 'true' : 'false');
        }
        if (!links || !animate || !window.jQuery) {
            section.classList.toggle('open', open);
            return;
        }
        var $links = window.jQuery(links).stop(true, true);
        if (open) {
            section.classList.add('open');
            $links.hide().slideDown(160, function () { links.style.display = ''; });
        } else {
            $links.slideUp(160, function () {
                section.classList.remove('open');
                links.style.display = '';
            });
        }
    }
    document.querySelectorAll('.ums-pm > button.ums-pm-head').forEach(function (head) {
        head.addEventListener('click', function (event) {
            event.preventDefault();
            event.stopPropagation();
            var section = head.parentElement;
            setSection(section, !section.classList.contains('open'), true);
        });
    });

    // ------------------------------------------------------------ active entry
    // The link of the current page (longest matching path) wherever its module is shown; a module shown in the
    // top bar can also be listed under More, so every link to that page is marked.
    function pathOf(url) {
        return url.split(';')[0].replace(/\/+$/, '');
    }
    var path = pathOf(location.pathname);
    var best = '';
    var matches = [];
    document.querySelectorAll('.ums-sidebar .nav-sidebar a.nav-link[href], .ums-topnav a[href], .ums-user-dropdown a.dropdown-item[href]')
        .forEach(function (link) {
            var href = link.getAttribute('href');
            if (!href || href.charAt(0) === '#') {
                return;
            }
            var target = pathOf(new URL(href, location.href).pathname);
            if (path === target || path.indexOf(target + '/') === 0) {
                matches.push({ link: link, target: target });
                if (target.length > best.length) {
                    best = target;
                }
            }
        });
    var activeInSidebar = null;
    matches.forEach(function (match) {
        if (match.target !== best) {
            return;
        }
        var link = match.link;
        link.classList.add('active');
        link.setAttribute('aria-current', 'page');
        // sidebar: open the groups around it and mark its module card
        var tree = link.closest('.nav-treeview');
        while (tree) {
            var group = tree.parentElement;
            group.classList.add('menu-open');
            tree = group.parentElement ? group.parentElement.closest('.nav-treeview') : null;
        }
        var card = link.closest('.ums-module');
        if (card) {
            card.classList.add('is-current');
        }
        if (link.closest('.ums-sidebar')) {
            activeInSidebar = link;
        }
        // top menu
        var item = link.closest('.ums-tn-item');
        if (item) {
            item.classList.add('is-current');
        }
        // user menu: open the module section that holds it
        var section = link.closest('.ums-pm');
        if (section) {
            section.classList.add('is-current');
            setSection(section, true, false);
        }
    });

    // keep the active sidebar entry visible in a long menu
    var scroller = document.querySelector('.ums-sidebar-menu');
    if (activeInSidebar && scroller) {
        var r = activeInSidebar.getBoundingClientRect();
        var s = scroller.getBoundingClientRect();
        if (r.bottom > s.bottom) {
            scroller.scrollTop += r.bottom - s.bottom + 40;
        }
    }

    // ------------------------------------------------------------ top menu: what does not fit goes under More
    var topnav = document.getElementById('ums-topnav');
    var more = topnav ? topnav.querySelector('.ums-tn-more') : null;
    if (!more) {
        return;
    }
    var topbar = topnav.closest('.ums-topbar');
    var items = [].slice.call(topnav.querySelectorAll('.ums-tn-item'));
    var sections = [].slice.call(more.querySelectorAll('.ums-tn-more-sec'));

    function fits(element) {
        return element.getBoundingClientRect().right <= topnav.getBoundingClientRect().right + 0.5;
    }

    function fitTopnav() {
        items.forEach(function (item) { item.classList.remove('ums-tn-off'); });
        more.classList.add('ums-tn-off');
        topbar.classList.remove('ums-tb-tight');
        var hidden = {};
        if (items.length && !fits(items[items.length - 1])) {
            more.classList.remove('ums-tn-off');
            for (var i = items.length - 1; i >= 0 && !fits(more); i--) {
                items[i].classList.add('ums-tn-off');
                hidden[items[i].getAttribute('data-tn')] = items[i];
            }
            if (!fits(more)) {
                topbar.classList.add('ums-tb-tight'); // no room even for More: hide the date
            }
        }
        var currentHidden = false;
        sections.forEach(function (section) {
            var item = hidden[section.getAttribute('data-tn')];
            section.hidden = !item;
            if (item && item.classList.contains('is-current')) {
                currentHidden = true;
            }
        });
        more.classList.toggle('is-current', currentHidden);
        topnav.classList.add('is-fitted');
    }

    var pending = false;
    function scheduleFit() {
        if (!pending) {
            pending = true;
            window.requestAnimationFrame(function () {
                pending = false;
                fitTopnav();
            });
        }
    }
    fitTopnav();
    // the top bar changes size with the window and when the sidebar is shown or hidden
    if (window.ResizeObserver) {
        new ResizeObserver(scheduleFit).observe(topbar);
    } else {
        window.addEventListener('resize', scheduleFit);
    }
    window.addEventListener('load', scheduleFit);
}());
