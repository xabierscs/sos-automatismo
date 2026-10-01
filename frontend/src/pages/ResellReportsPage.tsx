import { useEffect, useState } from "react";
import {
  getReport,
  startReport,
  type ReportExecution,
  type ReportType,
} from "../api/reports";
import { ConfirmDialog } from "../components/ConfirmDialog";

const OPTIONS: Array<{ type: ReportType; title: string; description: string }> =
  [
    {
      type: "PRODUCTOS",
      title: "Productos",
      description:
        "Catálogo, estado, seller, revisión, talla y fecha de venta.",
    },
    {
      type: "PEDIDOS",
      title: "Pedidos",
      description: "Pedidos, importes, mercados, shipping y estados de grupo.",
    },
    {
      type: "AMBOS",
      title: "Ambos",
      description:
        "Genera los dos cuadres, cada uno con su conexión exclusiva.",
    },
  ];

export function ResellReportsPage() {
  const [execution, setExecution] = useState<ReportExecution | null>(null);
  const [notificationClosed, setNotificationClosed] = useState(false);
  const [error, setError] = useState("");
  const [pendingReport, setPendingReport] = useState<ReportType | null>(null);
  const active =
    execution?.status === "PENDING" || execution?.status === "RUNNING";

  useEffect(() => {
    if (!active || !execution) return;
    const timer = window.setInterval(async () => {
      try {
        setExecution(await getReport(execution.id));
      } catch (reason) {
        setError(
          reason instanceof Error
            ? reason.message
            : "No se pudo consultar el progreso",
        );
      }
    }, 1200);
    return () => window.clearInterval(timer);
  }, [active, execution?.id]);

  async function run(type: ReportType) {
    setPendingReport(null);
    setError("");
    setNotificationClosed(false);
    try {
      setExecution(await startReport(type));
    } catch (reason) {
      setError(
        reason instanceof Error
          ? reason.message
          : "No se pudo iniciar el informe",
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
          <span>CUADRES / RESELL</span>
          <a className="home-link" href="/home">
            ← HOME
          </a>
        </div>
      </nav>
      <header className="task-hero reports-hero">
        <div>
          <span className="eyebrow">Export workspace</span>
          <h1>
            Resell
            <br />
            Informes.
          </h1>
        </div>
        <p>
          Genera XLSX mediante lectura JDBC y escritura streaming. Los ficheros
          se guardan bajo <b>result/resell-informes</b> sin sobrescribir
          resultados existentes.
        </p>
      </header>
      <section aria-labelledby="report-options">
        <div className="section-heading">
          <span>01</span>
          <h2 id="report-options">SELECCIONA INFORME</h2>
          <span>XLSX</span>
        </div>
        <div className="report-options">
          {OPTIONS.map((option, index) => (
            <article className="report-option" key={option.type}>
              <span>0{index + 1}</span>
              <h3>{option.title}</h3>
              <p>{option.description}</p>
              <button
                disabled={active}
                onClick={() => setPendingReport(option.type)}
              >
                GENERAR
              </button>
            </article>
          ))}
        </div>
      </section>
      {error && (
        <div className="toast toast-error" role="alert">
          <strong>ERROR</strong>
          <span>{error}</span>
        </div>
      )}
      {execution && !notificationClosed && (
        <ExecutionToast
          execution={execution}
          onClose={() => setNotificationClosed(true)}
        />
      )}
      <div className="page-footer">
        <span>SOS AUTOMATISMO</span>
        <span>RESELL INFORMES</span>
        <span>2026</span>
      </div>
      <ConfirmDialog
        open={pendingReport !== null}
        eyebrow="Generación de informe"
        title={`¿Generar informe de ${OPTIONS.find((option) => option.type === pendingReport)?.title.toLowerCase() ?? "Resell"}?`}
        description="Se iniciará una nueva ejecución en segundo plano y podrás seguir su progreso desde esta pantalla."
        confirmLabel="Generar informe"
        onCancel={() => setPendingReport(null)}
        onConfirm={() => {
          if (pendingReport) void run(pendingReport);
        }}
      />
    </main>
  );
}

function ExecutionToast({
  execution,
  onClose,
}: {
  execution: ReportExecution;
  onClose: () => void;
}) {
  const running =
    execution.status === "PENDING" || execution.status === "RUNNING";
  return (
    <aside
      className={`toast ${execution.status === "FAILED" ? "toast-error" : ""}`}
      role="status"
      aria-live="polite"
    >
      <div className="toast-title">
        <strong>
          {running
            ? "GENERANDO"
            : execution.status === "COMPLETED"
              ? "COMPLETADO"
              : "ERROR"}
        </strong>
        <span>
          {execution.percent == null ? "···" : `${execution.percent}%`}
        </span>
        {!running && (
          <button
            className="toast-close"
            type="button"
            aria-label="Cerrar notificación"
            onClick={onClose}
          >
            ×
          </button>
        )}
      </div>
      {running && (
        <div className="progress-track">
          <i style={{ width: `${execution.percent ?? 8}%` }} />
        </div>
      )}
      <span>{execution.stage.replaceAll("_", " ")}</span>
      <p>{execution.message}</p>
      <small>{execution.rows.toLocaleString("es-ES")} filas</small>
      {execution.files.map((file) => (
        <a className="download-link" href={file.downloadUrl} key={file.id}>
          DESCARGAR {file.name} ↘
        </a>
      ))}
    </aside>
  );
}
