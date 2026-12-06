/* Menu tree behaviour: expand/collapse and delete confirmation. */

document.addEventListener('DOMContentLoaded', function () {
    document.querySelectorAll('.tree-children.expanded').forEach(function (ul) {
        ul.style.maxHeight = 'none';
    });
    document.querySelectorAll('.tree-children.collapsed').forEach(function (ul) {
        ul.style.maxHeight = '0px';
    });

    $('#menuDeleteModal').on('show.bs.modal', function (event) {
        var trigger = event.relatedTarget;
        document.getElementById('menu-delete-confirm').setAttribute('href', trigger.getAttribute('data-href'));
        document.getElementById('menu-delete-message').textContent = trigger.getAttribute('data-message');
    });
});

function toggleNode(btn) {
    var parentNode = btn.closest('li');
    var childrenUl = parentNode.querySelector(':scope > .tree-children');
    if (!childrenUl) return;

    if (btn.classList.contains('expanded')) {
        childrenUl.style.maxHeight = childrenUl.scrollHeight + 'px';
        childrenUl.offsetHeight;
        childrenUl.style.maxHeight = '0px';
        childrenUl.classList.remove('expanded');
        childrenUl.classList.add('collapsed');
        btn.classList.remove('expanded');
    } else {
        childrenUl.classList.remove('collapsed');
        childrenUl.classList.add('expanded');
        childrenUl.style.maxHeight = childrenUl.scrollHeight + 'px';
        btn.classList.add('expanded');
        childrenUl.addEventListener('transitionend', function handler() {
            if (childrenUl.classList.contains('expanded')) {
                childrenUl.style.maxHeight = 'none';
            }
            childrenUl.removeEventListener('transitionend', handler);
        });
    }
}

function expandAll() {
    document.querySelectorAll('.tree-children.collapsed').forEach(function (ul) {
        ul.classList.remove('collapsed');
        ul.classList.add('expanded');
        ul.style.maxHeight = ul.scrollHeight + 'px';
        setTimeout(function () { ul.style.maxHeight = 'none'; }, 400);
    });
    document.querySelectorAll('.node-toggle').forEach(function (btn) {
        btn.classList.add('expanded');
    });
}

function collapseAll() {
    document.querySelectorAll('.tree-children.expanded').forEach(function (ul) {
        ul.style.maxHeight = ul.scrollHeight + 'px';
        ul.offsetHeight;
        ul.style.maxHeight = '0px';
        ul.classList.remove('expanded');
        ul.classList.add('collapsed');
    });
    document.querySelectorAll('.node-toggle').forEach(function (btn) {
        btn.classList.remove('expanded');
    });
}
