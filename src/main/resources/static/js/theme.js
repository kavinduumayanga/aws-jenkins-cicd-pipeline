(() => {
    "use strict";

    const root = document.documentElement;
    const storageKey = "deploypulse-theme";

    try {
        if (localStorage.getItem(storageKey) === "light") {
            root.dataset.theme = "light";
        }
    } catch {
        // The default theme still works when browser storage is blocked.
    }

    document.addEventListener("DOMContentLoaded", () => {
        const toggle = document.getElementById("theme-toggle");

        const updateToggle = () => {
            toggle.setAttribute("aria-pressed", String(root.dataset.theme === "light"));
        };

        updateToggle();
        toggle.addEventListener("click", () => {
            root.dataset.theme = root.dataset.theme === "light" ? "dark" : "light";
            updateToggle();

            try {
                localStorage.setItem(storageKey, root.dataset.theme);
            } catch {
                // The selected theme remains active for the current page.
            }
        });
    });
})();
