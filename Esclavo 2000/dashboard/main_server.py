from __future__ import annotations

import asyncio
import threading
import tkinter as tk

from core.bridge_server import EsclavoBridgeServer
from dashboard.app import EsclavoDashboardApp


def main() -> None:
    root = tk.Tk()
    app = EsclavoDashboardApp(root)
    # Desactiva el simulador de respaldo al conectar el servidor real
    app._simulate_demo_step = lambda: None  # type: ignore[method-assign]

    bridge = EsclavoBridgeServer(host="127.0.0.1", port=8765, dashboard_app=app)

    def run_asyncio_loop() -> None:
        asyncio.run(bridge.start())

    worker = threading.Thread(target=run_asyncio_loop, daemon=True)
    worker.start()

    root.mainloop()


if __name__ == "__main__":
    main()