import { useCallback, useEffect, useState } from "react";
import {
  controlConnections,
  getSystemStatus,
  type SystemStatus,
} from "./api/system";
import { StatusCard } from "./components/StatusCard";
import { ConfirmDialog } from "./components/ConfirmDialog";

const POLL_INTERVAL_MS = 4000;

export default function App() {
  const [status, setStatus] = useState<SystemStatus | null>(null);
  const [error, setError] = useState("");
  const [submitting, setSubmitting] = useState(false);
  const [pendingAction, setPendingAction] = useState<"stop" | "restart" | null>(
    null,
  );

  const refresh = useCallback(async () => {
    try {
      setStatus(await getSystemStatus());
      setError("");
    } catch (reason) {
      setStatus(null);
      setError(
        reason instanceof Error
          ? reason.message
          : "No se pudo consultar el sistema",
      );
    }
  }, []);

  useEffect(() => {
    void refresh();
    const timer = window.setInterval(() => void refresh(), POLL_INTERVAL_MS);
    return () => window.clearInterval(timer);
  }, [refresh]);

  async function runAction(action: "stop" | "restart") {
    setPendingAction(null);
    setSubmitting(true);
    try {
      await controlConnections(action);
      await refresh();
    } catch (reason) {
      setError(
        reason instanceof Error ? reason.message : "La operación ha fallado",
      );
    } finally {
      setSubmitting(false);
    }
  }

  const busy = submitting || status?.operationInProgress === true;
  const connected =
    status?.services.filter((service) => service.state === "CONNECTED")
      .length ?? 0;
  return (
    <main>
      <nav className="topbar" aria-label="Navegación principal">
        <a className="brand" href="/home">
          SOS / AUTOMATISMO
        </a>
        <div className="nav-meta">
          <span>PREOWNED SUPPORT</span>
          <a href="/home">← VOLVER A HOME</a>
        </div>
      </nav>

      <header className="hero">
        <div>
          <span className="eyebrow">Infrastructure control</span>
          <h1>
            Estado del
            <br />
            sistema.
          </h1>
        </div>
        <div className="hero-summary">
          <p>
            Supervisión local de túneles seguros y servicios HTTP como
            DataGravity.
          </p>
          <div className="summary-line">
            <span>{String(connected).padStart(2, "0")}</span>
            <small>CONEXIONES ACTIVAS</small>
          </div>
          <div
            className={`overall overall-${error ? "offline" : (status?.overallState.toLowerCase() ?? "loading")}`}
          >
            <i aria-hidden="true" />
            {error ? "OFFLINE" : (status?.overallState ?? "CARGANDO")}
          </div>
        </div>
      </header>

      {error && (
        <div className="error-banner" role="alert">
          {error}
        </div>
      )}

      <div className="section-heading">
        <span>01</span>
        <h2>Conexiones</h2>
        <span>ACTUALIZACIÓN AUTOMÁTICA</span>
      </div>

      <section className="status-grid" aria-label="Estado de servicios">
        {status?.services.map((service) => (
          <StatusCard key={service.service} status={service} />
        ))}
        {!status && !error && <p>Cargando estados…</p>}
      </section>

      <footer className="control-bar">
        <div>
          <span className="control-index">02 / CONTROL</span>
          <strong>Gestión de conexiones</strong>
          <span>
            {error
              ? "Servidor web no disponible"
              : busy
                ? "Operación en curso…"
                : "Servidor web disponible"}
          </span>
        </div>
        <div className="actions">
          <button
            className="secondary"
            disabled={busy || !!error}
            onClick={() => setPendingAction("stop")}
          >
            Parar
          </button>
          <button
            disabled={busy || !!error}
            onClick={() => setPendingAction("restart")}
          >
            Reiniciar
          </button>
        </div>
      </footer>

      <div className="page-footer">
        <span>SOS AUTOMATISMO</span>
        <span>INDITEX / PREOWNED</span>
        <span>2026</span>
      </div>
      <ConfirmDialog
        open={pendingAction !== null}
        eyebrow="Control de infraestructura"
        title={
          pendingAction === "stop"
            ? "¿Parar todas las conexiones?"
            : "¿Reiniciar todas las conexiones?"
        }
        description={
          pendingAction === "stop"
            ? "Los servicios conectados se detendrán hasta que se ordene un reinicio."
            : "Las conexiones activas se cerrarán y volverán a iniciarse de forma automática."
        }
        confirmLabel={
          pendingAction === "stop" ? "Parar conexiones" : "Reiniciar"
        }
        destructive={pendingAction === "stop"}
        onCancel={() => setPendingAction(null)}
        onConfirm={() => {
          if (pendingAction) void runAction(pendingAction);
        }}
      />
    </main>
  );
}
