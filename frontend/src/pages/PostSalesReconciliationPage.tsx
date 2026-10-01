import { useEffect, useState } from "react";
import {
  getPostSales,
  openPostSalesFolder,
  openPostSalesResult,
  startPostSales,
  type PostSalesExecution,
} from "../api/postSales";
import { ConfirmDialog } from "../components/ConfirmDialog";

export function PostSalesReconciliationPage() {
  const [execution, setExecution] = useState<PostSalesExecution | null>(null);
  const [confirming, setConfirming] = useState(false);
  const [error, setError] = useState("");
  const active =
    execution?.status === "PENDING" || execution?.status === "RUNNING";

  useEffect(() => {
    if (!active || !execution) return;
    const timer = window.setInterval(async () => {
      try {
        setExecution(await getPostSales(execution.id));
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

  async function start() {
    setConfirming(false);
    setError("");
    try {
      setExecution(await startPostSales());
    } catch (reason) {
      setError(
        reason instanceof Error
          ? reason.message
          : "No se pudo iniciar el cuadre",
      );
    }
  }

  async function open(target: "file" | "folder") {
    if (!execution) return;
    try {
      await openPostSalesResult(execution.id, target);
    } catch (reason) {
      setError(
        reason instanceof Error
          ? reason.message
          : "No se pudo abrir el resultado",
      );
    }
  }

  async function openResultsFolder() {
    try {
      await openPostSalesFolder();
    } catch (reason) {
      setError(
        reason instanceof Error
          ? reason.message
          : "No se pudo abrir la carpeta de resultados",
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
          <span>CUADRES / POSTVENTA</span>
          <a className="home-link" href="/home">
            ← HOME
          </a>
        </div>
      </nav>
      <header className="task-hero reports-hero">
        <div>
          <span className="eyebrow">Venta / Postventa</span>
          <h1>
            Cuadre
            <br />
            Postventa.
          </h1>
        </div>
        <p>
          Cruza los pedidos de Venta en Aurora con Postventa en MongoDB, valida
          sus estados y genera un XLSX bajo <b>result/cuadre-postventa</b>.
        </p>
      </header>
      <section
        className="postsales-workspace"
        aria-labelledby="postsales-title"
      >
        <div>
          <span className="operation-code">REC-02 / FULL OUTER JOIN</span>
          <h2 id="postsales-title">Ejecutar conciliación</h2>
          <p>
            Se consultarán todos los pedidos operativos desde septiembre de
            2023. El resultado incluye el detalle del cruce, equivalencias de
            estado y una hoja resumen.
          </p>
        </div>
        <div className="postsales-actions">
          <button
            className="secondary"
            type="button"
            onClick={() => void openResultsFolder()}
          >
            ABRIR EN EXPLORADOR
          </button>
          <button disabled={active} onClick={() => setConfirming(true)}>
            {active ? "CUADRE EN CURSO" : "EJECUTAR CUADRE"}
          </button>
        </div>
      </section>
      {error && (
        <div className="error-banner" role="alert">
          {error}
        </div>
      )}
      <div className="page-footer">
        <span>SOS AUTOMATISMO</span>
        <span>CUADRE POSTVENTA</span>
        <span>2026</span>
      </div>
      <ConfirmDialog
        open={confirming}
        eyebrow="Consulta masiva"
        title="¿Ejecutar Cuadre Postventa?"
        description="Se consultarán Aurora y MongoDB en segundo plano. El progreso permanecerá visible hasta que termine la tarea."
        confirmLabel="Ejecutar cuadre"
        onCancel={() => setConfirming(false)}
        onConfirm={() => void start()}
      />
      {execution && (
        <ProgressDialog
          execution={execution}
          onClose={() => setExecution(null)}
          onOpen={open}
        />
      )}
    </main>
  );
}

function ProgressDialog({
  execution,
  onClose,
  onOpen,
}: {
  execution: PostSalesExecution;
  onClose: () => void;
  onOpen: (target: "file" | "folder") => void;
}) {
  const running =
    execution.status === "PENDING" || execution.status === "RUNNING";
  const result = execution.result;
  return (
    <div className="progress-backdrop">
      <section
        className={`progress-dialog ${execution.status === "FAILED" ? "progress-dialog-error" : ""}`}
        role="dialog"
        aria-modal="true"
        aria-labelledby="progress-dialog-title"
        aria-live="polite"
      >
        <div className="confirm-dialog-topline">
          <span>CUADRE POSTVENTA</span>
          <span>
            {execution.percent == null ? "···" : `${execution.percent}%`}
          </span>
        </div>
        <div className="progress-dialog-content">
          <span className="eyebrow">
            {execution.stage.replaceAll("_", " ")}
          </span>
          <h2 id="progress-dialog-title">
            {running
              ? "Tarea en progreso"
              : execution.status === "COMPLETED"
                ? "Cuadre completado"
                : "La tarea ha fallado"}
          </h2>
          <div className="progress-track">
            <i style={{ width: `${execution.percent ?? 100}%` }} />
          </div>
          <p>{execution.message}</p>
          <small>
            {execution.rows.toLocaleString("es-ES")} registros procesados
          </small>
          {result && (
            <div className="postsales-summary">
              <span>
                <b>{result.matched.toLocaleString("es-ES")}</b> CUADRADOS
              </span>
              <span>
                <b>{result.onlySql.toLocaleString("es-ES")}</b> SOLO SQL
              </span>
              <span>
                <b>{result.onlyMongo.toLocaleString("es-ES")}</b> SOLO MONGO
              </span>
              <span>
                <b>{result.review.toLocaleString("es-ES")}</b> REVISAR
              </span>
            </div>
          )}
        </div>
        {!running && (
          <div className="confirm-dialog-actions progress-dialog-actions">
            <button className="secondary" type="button" onClick={onClose}>
              Cerrar
            </button>
            {result && (
              <button
                className="secondary"
                type="button"
                onClick={() => onOpen("folder")}
              >
                Ir a la carpeta
              </button>
            )}
            {result && (
              <button type="button" onClick={() => onOpen("file")}>
                Abrir archivo
              </button>
            )}
          </div>
        )}
      </section>
    </div>
  );
}
