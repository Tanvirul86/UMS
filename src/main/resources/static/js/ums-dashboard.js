/* Home dashboard behaviour (templates/dashboard.html). */
(function () {
    'use strict';

    var root = document.querySelector('.ums-dash');
    if (!root) {
        return;
    }

    // Recent Activities: show the older entries too
    var activities = root.querySelector('.ums-activities');
    var viewAll = root.querySelector('.ums-viewall');
    if (activities && viewAll) {
        viewAll.addEventListener('click', function () {
            var open = activities.classList.toggle('is-expanded');
            viewAll.querySelector('span').textContent = open ? 'Show Less' : 'View All';
            viewAll.setAttribute('aria-expanded', open ? 'true' : 'false');
        });
    }

    // Quick actions that cannot be used (module not built yet, or no permission): explain instead of navigating
    var toast = document.getElementById('ums-toast');
    var timer = null;
    root.querySelectorAll('[data-ums-note]').forEach(function (action) {
        action.addEventListener('click', function (event) {
            event.preventDefault();
            if (!toast) {
                return;
            }
            toast.textContent = action.getAttribute('data-ums-note');
            toast.classList.add('show');
            clearTimeout(timer);
            timer = setTimeout(function () {
                toast.classList.remove('show');
            }, 2800);
        });
    });
}());
