import { useEffect, useState } from "react";
import {
  getDailyTasks,
  startDailyTasks,
  type DailyTaskExecution,
} from "../api/dailyTasks";
import { ConfirmDialog } from "../components/ConfirmDialog";

const templates = [
  "Informe Denuncias",
  "Cuadre Venta - Postventa",
  "Reindexado grids descuadradas",
  "Revisión de productos (AMANDA)",
];

export function DailyTasksPage() {
  const [execution, setExecution] = useState<DailyTaskExecution | null>(null);
  const [confirming, setConfirming] = useState(false);
  const [error, setError] = useState("");
  const active =
    execution?.status === "PENDING" || execution?.status === "RUNNING";

  useEffect(() => {
    if (!active || !execution) return;
    const timer = window.setInterval(async () => {
      try {
        setExecution(await getDailyTasks(execution.id));
      } catch (reason) {
        setError(
          reason instanceof Error
            ? reason.message
            : "No se pudo consultar el progreso",
        );
      }
    }, 800);
    return () => window.clearInterval(timer);
  }, [active, execution?.id]);

  async function start() {
    setConfirming(false);
    setError("");
    try {
      setExecution(await startDailyTasks());
    } catch (reason) {
      setError(
        reason instanceof Error
          ? reason.message
          : "No se pudieron iniciar las tareas diarias",
      );
    }
  }

  return (
    <main>
      <nav className="topbar" aria-label="Navegación principal">
        <a className="brand" href="/home">
          SOS / AUTOMATISMO
        </a>
        <div className="nav-meta">
          <span>TAREAS OPERATIVAS / JIRA</span>
          <a className="home-link" href="/home">
            ← HOME
          </a>
        </div>
      </nav>
      <header className="task-hero daily-tasks-hero">
        <div>
          <span className="eyebrow">Rutina operativa</span>
          <h1>
            Tareas
            <br />
            diarias.
          </h1>
        </div>
        <p>
          Crea las cuatro solicitudes de mantenimiento en Jira Service Desk y
          las vincula automáticamente con la actividad <b>ACTI-19295</b>.
        </p>
      </header>

      <section className="daily-tasks-workspace" aria-labelledby="daily-title">
        <div className="daily-tasks-intro">
          <span className="operation-code">OPS-01 / JIRA SERVICE DESK</span>
          <h2 id="daily-title">Crear tareas del día</h2>
          <p>
            Los títulos y descripciones usarán la fecha actual. La operación se
            ejecuta de forma secuencial para conservar el progreso de cada
            solicitud.
          </p>
          <button disabled={active} onClick={() => setConfirming(true)}>
            {active ? "CREACIÓN EN CURSO" : "CREAR TAREAS DIARIAS"}
          </button>
        </div>
        <ol className="daily-template-list">
          {templates.map((template, index) => (
            <li key={template}>
              <span>{String(index + 1).padStart(2, "0")}</span>
              <strong>{template}</strong>
              <small>ITSMECOM</small>
            </li>
          ))}
        </ol>
      </section>

      {error && (
        <div className="error-banner" role="alert">
          {error}
        </div>
      )}
      <div className="page-footer">
        <span>SOS AUTOMATISMO</span>
        <span>TAREAS DIARIAS</span>
        <span>2026</span>
      </div>
      <ConfirmDialog
        open={confirming}
        eyebrow="Creación en Jira"
        title="¿Crear las cuatro tareas diarias?"
        description="Se crearán cuatro solicitudes ITSMECOM y se asignará ACTI-19295 a cada una. El progreso permanecerá visible hasta finalizar."
        confirmLabel="Crear tareas"
        onCancel={() => setConfirming(false)}
        onConfirm={() => void start()}
      />
      {execution && (
        <DailyTasksProgress
          execution={execution}
          onClose={() => setExecution(null)}
        />
      )}
    </main>
  );
}

function DailyTasksProgress({
  execution,
  onClose,
}: {
  execution: DailyTaskExecution;
  onClose: () => void;
}) {
  const running =
    execution.status === "PENDING" || execution.status === "RUNNING";
  return (
    <div className="progress-backdrop">
      <section
        className={`progress-dialog ${execution.status === "FAILED" ? "progress-dialog-error" : ""}`}
        role="dialog"
        aria-modal="true"
        aria-labelledby="daily-progress-title"
        aria-live="polite"
      >
        <div className="confirm-dialog-topline">
          <span>TAREAS DIARIAS / JIRA</span>
          <span>{execution.percent}%</span>
        </div>
        <div className="progress-dialog-content">
          <span className="eyebrow">
            {execution.stage.replaceAll("_", " ")}
          </span>
          <h2 id="daily-progress-title">
            {running
              ? "Creando solicitudes"
              : execution.status === "COMPLETED"
                ? "Tareas completadas"
                : "La operación ha fallado"}
          </h2>
          <div className="progress-track">
            <i style={{ width: `${execution.percent}%` }} />
          </div>
          <p>{execution.message}</p>
          <small>
            {execution.completedTasks} de {execution.totalTasks} tareas
            completadas
          </small>
          {execution.issueKeys.length > 0 && (
            <div className="daily-issue-list">
              {execution.issueKeys.map((issueKey) => (
                <a
                  href={`https://jira.inditex.com/jira/browse/${issueKey}`}
                  key={issueKey}
                  rel="noreferrer"
                  target="_blank"
                >
                  {issueKey} <span>↗</span>
                </a>
              ))}
            </div>
          )}
        </div>
        {!running && (
          <div className="confirm-dialog-actions progress-dialog-actions">
            <button type="button" onClick={onClose}>
              Cerrar
            </button>
          </div>
        )}
      </section>
    </div>
  );
}
