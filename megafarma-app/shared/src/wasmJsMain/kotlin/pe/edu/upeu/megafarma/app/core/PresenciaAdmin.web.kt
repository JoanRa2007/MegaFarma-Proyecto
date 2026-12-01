package pe.edu.upeu.megafarma.app.core

@OptIn(kotlin.js.ExperimentalWasmJsInterop::class)
actual fun observarSalidaAdmin(servidor: String, token: String, instancia: String): Unit = js("""
    (() => {
        const key = "__megafarmaAdminPageHide";
        if (window[key]) window.removeEventListener("pagehide", window[key]);
        const alCerrar = evento => {
            if (evento.persisted) return;
            const url = servidor + "/api/v1/auth/traspaso/presencia?instancia=" + encodeURIComponent(instancia);
            window.fetch(url, {
                method: "POST",
                headers: { Authorization: "Bearer " + token, "Content-Type": "text/plain" },
                body: "CERRADA",
                keepalive: true
            }).catch(() => {});
        };
        window[key] = alCerrar;
        window.addEventListener("pagehide", alCerrar);
    })()
""")

@OptIn(kotlin.js.ExperimentalWasmJsInterop::class)
actual fun dejarDeObservarSalidaAdmin(): Unit = js("""
    (() => {
        const key = "__megafarmaAdminPageHide";
        if (window[key]) window.removeEventListener("pagehide", window[key]);
        delete window[key];
    })()
""")
