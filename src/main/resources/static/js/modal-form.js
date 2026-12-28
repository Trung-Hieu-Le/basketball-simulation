/* Add/edit forms open in a modal; delete asks for confirmation in a modal.
   The form pages stay normal pages too (no JavaScript = same forms as full pages).
   A link with data-modal-form loads its page, takes #form-content and shows it in #form-modal.
   Submitting posts with fetch: validation errors re-render the form in the modal, success swaps the list page. */
(function () {
    const modalEl = document.getElementById('form-modal');
    if (!modalEl) { return; }
    const modal = new bootstrap.Modal(modalEl);
    const body = document.getElementById('form-modal-body');
    const title = document.getElementById('form-modal-title');
    const confirmEl = document.getElementById('confirm-modal');
    const confirmModal = new bootstrap.Modal(confirmEl);

    function mount(html) {
        const doc = new DOMParser().parseFromString(html, 'text/html');
        const content = doc.getElementById('form-content');
        if (!content) { return false; }
        const h1 = content.querySelector('h1');
        title.textContent = h1 ? h1.textContent : '';
        if (h1) { h1.remove(); }
        body.replaceChildren(...content.childNodes);
        window.initPickers(body);
        return true;
    }

    document.addEventListener('click', async function (e) {
        const link = e.target.closest('[data-modal-form]');
        if (link) {
            e.preventDefault();
            try {
                const res = await fetch(link.href);
                if (res.ok && mount(await res.text())) { modal.show(); return; }
            } catch (err) { /* fall through to a normal page load */ }
            window.location.href = link.href;
            return;
        }
        const del = e.target.closest('[data-confirm]');
        if (del) {
            document.getElementById('confirm-form').action = del.dataset.action;
            document.getElementById('confirm-text').textContent = del.dataset.message;
            document.getElementById('confirm-submit').textContent = del.dataset.label || 'Delete';
            confirmModal.show();
        }
    });

    body.addEventListener('submit', async function (e) {
        e.preventDefault();
        const form = e.target;
        let res;
        try {
            res = await fetch(form.action, { method: 'POST', body: new URLSearchParams(new FormData(form)) });
        } catch (err) { form.submit(); return; }
        const html = await res.text();
        if (res.redirected) {
            // success: show the list page the server redirected to (including its flash message)
            const doc = new DOMParser().parseFromString(html, 'text/html');
            document.querySelector('main').replaceWith(doc.querySelector('main'));
            const flash = document.getElementById('flash');
            if (flash && doc.getElementById('flash')) { flash.replaceWith(doc.getElementById('flash')); }
            history.replaceState(null, '', res.url);
            modal.hide();
        } else if (!mount(html)) {
            window.location.reload();
        }
    });
})();
