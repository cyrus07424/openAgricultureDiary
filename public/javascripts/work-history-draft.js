// Local draft for the work-history create form (issue #117 follow-up).
// Saves the in-progress entry to localStorage so it survives going offline
// or closing the page, and restores it into empty fields on the next visit.
// The draft is cleared once the form is submitted.
(function () {
    "use strict";
    var STORAGE_KEY = "oad-work-history-draft-v1";
    var FIELD_NAMES = ["date", "startTime", "endTime", "field.id", "crop.id", "pesticide.id", "content"];

    document.addEventListener("DOMContentLoaded", function () {
        var content = document.getElementById("content");
        var status = document.getElementById("draftSaveStatus");
        var clearButton = document.getElementById("draftClearButton");
        if (!content || !content.form) {
            return;
        }
        var form = content.form;

        function field(name) {
            return form.elements.namedItem(name);
        }

        function collect() {
            var draft = {};
            var hasValue = false;
            FIELD_NAMES.forEach(function (name) {
                var el = field(name);
                if (el && el.value) {
                    draft[name] = el.value;
                    hasValue = true;
                }
            });
            return hasValue ? draft : null;
        }

        function save() {
            try {
                var draft = collect();
                if (draft) {
                    draft.savedAt = new Date().toISOString();
                    window.localStorage.setItem(STORAGE_KEY, JSON.stringify(draft));
                } else {
                    window.localStorage.removeItem(STORAGE_KEY);
                }
            } catch (e) {
                // Storage may be unavailable (private mode, quota); drafting is best-effort.
            }
        }

        function restore() {
            var raw;
            try {
                raw = window.localStorage.getItem(STORAGE_KEY);
            } catch (e) {
                return;
            }
            if (!raw) {
                return;
            }
            var draft;
            try {
                draft = JSON.parse(raw);
            } catch (e) {
                return;
            }
            var restored = false;
            FIELD_NAMES.forEach(function (name) {
                var el = field(name);
                // Never overwrite values the server prefilled (e.g. the copy flow).
                if (el && !el.value && draft[name]) {
                    el.value = draft[name];
                    el.dispatchEvent(new Event("input", { bubbles: true }));
                    el.dispatchEvent(new Event("change", { bubbles: true }));
                    restored = true;
                }
            });
            if (restored && status && status.getAttribute("data-restored-message")) {
                status.textContent = status.getAttribute("data-restored-message");
            }
            if (clearButton) {
                clearButton.hidden = false;
            }
        }

        form.addEventListener("input", save);
        form.addEventListener("change", save);
        form.addEventListener("submit", function () {
            try {
                window.localStorage.removeItem(STORAGE_KEY);
            } catch (e) {
                // Ignore: a stale draft restoring into empty fields is harmless.
            }
        });
        if (clearButton) {
            clearButton.addEventListener("click", function () {
                try {
                    window.localStorage.removeItem(STORAGE_KEY);
                } catch (e) {
                    // Ignore storage errors; the button still hides below.
                }
                if (status) {
                    status.textContent = "";
                }
                clearButton.hidden = true;
            });
        }
        restore();
    });
})();
