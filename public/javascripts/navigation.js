document.addEventListener('DOMContentLoaded', function () {
    var bestLink = null;
    var bestLength = -1;
    document.querySelectorAll('.nav-sidebar .nav-link').forEach(function (link) {
        var path = new URL(link.href).pathname;
        if (window.location.pathname === path || window.location.pathname.startsWith(path + '/')) {
            // Keep only the most specific (longest) match so that nested pages
            // such as /work-history/pesticide-summary highlight a single item.
            if (path.length > bestLength) {
                bestLink = link;
                bestLength = path.length;
            }
        }
    });
    if (bestLink) {
        bestLink.classList.add('active');
        bestLink.setAttribute('aria-current', 'page');
    }
});
