(() => {
    "use strict";

    const refreshInterval = 5000;
    const requestTimeout = 4000;
    const endpoints = document.body.dataset;
    const dateFormat = new Intl.DateTimeFormat("en-GB", {
        day: "2-digit", month: "short", year: "numeric",
        hour: "2-digit", minute: "2-digit", second: "2-digit",
        hourCycle: "h23", timeZone: "UTC", timeZoneName: "short"
    });
    const infoFields = ["application", "version", "buildNumber", "commitHash", "environment",
        "platform", "javaVersion", "springBootVersion"];
    const infoElements = document.querySelectorAll("[data-info]");
    const runtimeElements = document.querySelectorAll("[data-runtime]");
    const connectionMessage = document.getElementById("connection-message");
    const hostnameRow = document.getElementById("hostname-row");

    let lastInfo = null;
    let lastRuntime = null;
    let refreshing = false;

    function setText(id, value) {
        const element = document.getElementById(id);
        if (element.textContent !== value) {
            element.textContent = value;
        }
    }

    function setState(id, state) {
        document.getElementById(id).dataset.state = state;
    }

    function isTimestamp(value) {
        return typeof value === "string" && Number.isFinite(Date.parse(value));
    }

    function setTimestamp(element, value, fallback) {
        if (isTimestamp(value)) {
            const date = new Date(value);
            element.dateTime = date.toISOString();
            element.textContent = dateFormat.format(date);
        } else {
            element.removeAttribute("datetime");
            element.textContent = fallback;
        }
    }

    async function requestJson(url, acceptUnavailable = false) {
        const controller = new AbortController();
        const timeout = window.setTimeout(() => controller.abort(), requestTimeout);

        try {
            const response = await fetch(url, {
                cache: "no-store",
                headers: { Accept: "application/json" },
                signal: controller.signal
            });

            if (!response.ok && !(acceptUnavailable && response.status === 503)) {
                throw new Error("Endpoint returned HTTP " + response.status);
            }

            return { body: await response.json(), ok: response.ok };
        } finally {
            window.clearTimeout(timeout);
        }
    }

    async function getInfo() {
        const { body } = await requestJson(endpoints.infoUrl);
        if (!body || !infoFields.every(field => typeof body[field] === "string")
                || !(body.buildTime === null || isTimestamp(body.buildTime))) {
            throw new Error("Invalid application metadata");
        }
        return body;
    }

    async function getRuntime() {
        const { body } = await requestJson(endpoints.statusUrl);
        if (!body || !["RUNNING", "NOT_READY"].includes(body.status)
                || !isTimestamp(body.startupTime) || !isTimestamp(body.timestamp)
                || !Number.isSafeInteger(body.uptimeSeconds) || body.uptimeSeconds < 0
                || typeof body.formattedUptime !== "string") {
            throw new Error("Invalid runtime status");
        }
        return body;
    }

    async function getHealth() {
        const { body, ok } = await requestJson(endpoints.healthUrl, true);
        if (!body || typeof body.status !== "string" || !body.status.trim()) {
            throw new Error("Invalid health status");
        }
        if (!ok && !["DOWN", "OUT_OF_SERVICE"].includes(body.status)) {
            throw new Error("Health endpoint unavailable");
        }
        return body.status;
    }

    function renderFields(elements, datasetKey, data, stale) {
        for (const element of elements) {
            const value = data?.[element.dataset[datasetKey]];
            const isTime = element instanceof HTMLTimeElement;
            const container = element.closest("dd");
            container.querySelector(".stale-tag")?.remove();

            if (isTime) {
                setTimestamp(element, value, data ? "Unknown" : "Unavailable");
            } else {
                element.textContent = value || (data ? "Unknown" : "Unavailable");
            }

            if (stale && value) {
                const tag = document.createElement("span");
                tag.className = "stale-tag";
                tag.textContent = "Stale";
                container.append(tag);
            }
        }
    }

    function renderRuntime(status) {
        const state = status === "RUNNING" ? "healthy" : "unavailable";
        const label = status === "RUNNING" ? "Running" : status === "NOT_READY" ? "Not ready" : "Unavailable";
        setState("runtime-state", state);
        setText("runtime-label", label);
    }

    function renderHealth(status) {
        const endpointAvailable = status !== null;
        let state = "unavailable";
        let label = "Unavailable";
        let description = endpointAvailable ? "Actuator could not verify health." : "Health check could not be reached.";

        if (status === "UP") {
            state = "healthy";
            label = "Healthy";
            description = "Spring Boot Actuator reports UP.";
        } else if (status === "DOWN" || status === "OUT_OF_SERVICE") {
            state = "unhealthy";
            label = "Unhealthy";
            description = "Spring Boot Actuator reports " + status.replaceAll("_", " ") + ".";
        }

        setState("header-health", state);
        setState("health-card", state);
        setText("header-health-text", state === "unavailable" ? "Health unavailable" : label);
        setText("health-label", label);
        setText("health-description", description);
        setState("endpoint-state", endpointAvailable ? "healthy" : "unavailable");
        setText("endpoint-label", endpointAvailable ? "Reachable" : "Unavailable");
    }

    async function refresh() {
        if (refreshing) {
            return;
        }

        refreshing = true;
        try {
            const [info, runtime, health] = await Promise.allSettled([getInfo(), getRuntime(), getHealth()]);
            const infoFresh = info.status === "fulfilled";
            const runtimeFresh = runtime.status === "fulfilled";
            const healthFresh = health.status === "fulfilled";

            if (infoFresh) {
                lastInfo = info.value;
            }
            if (runtimeFresh) {
                lastRuntime = runtime.value;
            }

            renderFields(infoElements, "info", lastInfo, !infoFresh);
            renderFields(runtimeElements, "runtime", lastRuntime, !runtimeFresh);
            hostnameRow.hidden = !lastInfo?.hostname;
            renderRuntime(runtimeFresh ? runtime.value.status : null);
            renderHealth(healthFresh ? health.value : null);

            connectionMessage.hidden = infoFresh && runtimeFresh && healthFresh;
            if (connectionMessage.hidden) {
                setTimestamp(document.getElementById("last-refresh"), new Date().toISOString());
            } else {
                setState("connection-message", "unavailable");
                setText("connection-message", !infoFresh && !runtimeFresh && !healthFresh
                    ? "Disconnected. Retrying automatically."
                    : "Some endpoint data is unavailable. Retrying automatically.");
            }
        } finally {
            refreshing = false;
        }
    }

    connectionMessage.hidden = false;
    refresh();
    window.setInterval(refresh, refreshInterval);
})();
