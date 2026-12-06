/* UMS shell (loaded on every page by main.html): the active menu entry (sidebar, top menu or the user menu under
   My Profile), the module sections of the user menu, and keeping the top menu on one line. */
(function () {
    'use strict';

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

    // ------------------------------------------------------------ bell: refresh the unread count every minute
    var bell = document.getElementById('ums-bell');
    var bellCount = bell ? bell.querySelector('.ums-bell-count') : null;
    if (bell && bellCount && window.fetch) {
        window.setInterval(function () {
            fetch(bell.getAttribute('data-count-url'), { credentials: 'same-origin', headers: { 'Accept': 'application/json' } })
                .then(function (r) { return r.ok ? r.json() : null; })
                .then(function (data) {
                    if (!data || typeof data.unread !== 'number') return;
                    bellCount.textContent = data.unread > 99 ? '99+' : String(data.unread);
                    bellCount.hidden = data.unread === 0;
                    bell.title = data.unread ? data.unread + ' unread notifications' : 'No new notifications';
                })
                .catch(function () { /* offline or signed out: keep the last count */ });
        }, 60000);
    }

    // ------------------------------------------------------------ top menu: always one line
    // Every menu stays visible. When they do not fit, step by step: hide the menu icons, and as a last resort
    // let the menu scroll sideways (ums-shell.css: .ums-tb-compact / .ums-tb-scroll).
    var topnav = document.getElementById('ums-topnav');
    var topbar = topnav ? topnav.closest('.ums-topbar') : null;
    if (!topbar) {
        return;
    }
    var steps = ['ums-tb-compact', 'ums-tb-scroll'];

    function fits() {
        return topnav.scrollWidth <= topnav.clientWidth + 1;
    }

    function fitTopnav() {
        steps.forEach(function (step) { topbar.classList.remove(step); });
        for (var i = 0; i < steps.length && !fits(); i++) {
            topbar.classList.add(steps[i]);
        }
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
    // the space changes with the window width and when the sidebar is shown or hidden
    if (window.ResizeObserver) {
        new ResizeObserver(scheduleFit).observe(topbar);
    } else {
        window.addEventListener('resize', scheduleFit);
    }
    window.addEventListener('load', scheduleFit);
}());
