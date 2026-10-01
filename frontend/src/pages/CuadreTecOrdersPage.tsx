import { useCallback, useEffect, useState } from "react";
import {
  getTec,
  getTecRows,
  exportTecWorkspace,
  importTecWorkspace,
  openTec,
  openTecUrls,
  openTecWorkspaceFolder,
  saveTecComments,
  startTec,
  type TecExecution,
  type TecRows,
} from "../api/cuadreTec";
import { ConfirmDialog } from "../components/ConfirmDialog";

const emptyFilters = {
  search: "",
  store: "",
  status: "",
  caseName: "",
  priority: "",
};

function caseColor(caso: string) {
  const normalized = caso.trim().toUpperCase();
  if (normalized.startsWith("OK")) return "case-ok";
  if (normalized.startsWith("ERROR") || normalized.startsWith("KO"))
    return "case-error";
  return normalized ? "case-review" : "case-empty";
}

export function CuadreTecOrdersPage() {
  const [data, setData] = useState<TecRows | null>(null);
  const [filters, setFilters] = useState(emptyFilters);
  const [search, setSearch] = useState("");
  const [page, setPage] = useState(0);
  const [pageInput, setPageInput] = useState("1");
  const [changes, setChanges] = useState<Record<string, string>>({});
  const [selected, setSelected] = useState<Set<string>>(new Set());
  const [execution, setExecution] = useState<TecExecution | null>(null);
  const [confirm, setConfirm] = useState<"execute" | "urls" | null>(null);
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");
  const [openingUrls, setOpeningUrls] = useState(false);
  const [workspaceBusy, setWorkspaceBusy] = useState<
    "export" | "import" | null
  >(null);
  const [operationToast, setOperationToast] = useState<{
    title: string;
    message: string;
    status: "running" | "success" | "error";
  } | null>(null);
  const [importFile, setImportFile] = useState<File | null>(null);
  const totalPages = Math.max(1, Math.ceil((data?.filteredTotal ?? 0) / 100));
  useEffect(() => {
    const timer = setTimeout(() => {
      setFilters((value) => ({ ...value, search }));
      setPage(0);
    }, 300);
    return () => clearTimeout(timer);
  }, [search]);
  const load = useCallback(
    async (signal?: AbortSignal) => {
      try {
        setData(await getTecRows({ page, size: 100, ...filters }, signal));
        setError("");
      } catch (reason) {
        if (reason instanceof DOMException && reason.name === "AbortError")
          return;
        setError(
          reason instanceof Error
            ? reason.message
            : "No se pudo cargar la tabla",
        );
      }
    },
    [page, filters],
  );
  useEffect(() => {
    const controller = new AbortController();
    void load(controller.signal);
    return () => controller.abort();
  }, [load]);
  useEffect(() => {
    if (page >= totalPages) setPage(totalPages - 1);
  }, [page, totalPages]);
  useEffect(() => setPageInput(String(page + 1)), [page]);
  useEffect(() => {
    if (!pageInput.trim()) return;
    const requested = Number(pageInput);
    if (!Number.isFinite(requested)) return;
    const nextPage =
      Math.min(totalPages, Math.max(1, Math.trunc(requested))) - 1;
    if (nextPage === page) return;
    const timer = window.setTimeout(() => setPage(nextPage), 350);
    return () => window.clearTimeout(timer);
  }, [pageInput, page, totalPages]);

  function applyPageInput() {
    const requested = Number(pageInput);
    const nextPage = Number.isFinite(requested)
      ? Math.min(totalPages, Math.max(1, Math.trunc(requested)))
      : page + 1;
    setPageInput(String(nextPage));
    setPage(nextPage - 1);
  }
  useEffect(() => {
    if (!execution || !["PENDING", "RUNNING"].includes(execution.status))
      return;
    const timer = setInterval(async () => {
      const next = await getTec(execution.id);
      setExecution(next);
      if (next.status === "COMPLETED") void load();
    }, 1000);
    return () => clearInterval(timer);
  }, [execution?.id, execution?.status, load]);
  async function execute() {
    setConfirm(null);
    try {
      setExecution(await startTec());
    } catch (reason) {
      setError(
        reason instanceof Error ? reason.message : "No se pudo ejecutar",
      );
    }
  }
  async function save() {
    const payload = Object.entries(changes).map(([recordId, comment]) => ({
      recordId: Number(recordId),
      comment,
      expectedVersion:
        data?.items.find((row) => row.recordId === Number(recordId))
          ?.commentVersion ?? 0,
    }));
    try {
      const result = await saveTecComments(payload);
      setChanges({});
      setNotice(
        `${result.updated} comentarios guardados${result.errors.length ? `; ${result.errors.length} errores` : ""}`,
      );
      await load();
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : "No se pudo guardar");
    }
  }
  async function exportWorkspace() {
    setWorkspaceBusy("export");
    setOperationToast({
      title: "Exportando workspace",
      message: "Preparando datos, histórico y comentarios...",
      status: "running",
    });
    try {
      const result = await exportTecWorkspace();
      setNotice(`Workspace creado: ${result.basename}`);
      const link = document.createElement("a");
      link.href = result.downloadUrl;
      link.download = result.basename;
      link.click();
      setOperationToast({
        title: "Workspace exportado",
        message: result.basename,
        status: "success",
      });
    } catch (reason) {
      const message =
        reason instanceof Error ? reason.message : "No se pudo exportar";
      setError(message);
      setOperationToast({
        title: "Error al exportar",
        message,
        status: "error",
      });
    } finally {
      setWorkspaceBusy(null);
    }
  }
  async function importWorkspace() {
    if (!importFile) return;
    setWorkspaceBusy("import");
    setOperationToast({
      title: "Importando workspace",
      message: "Validando el paquete y creando un backup previo...",
      status: "running",
    });
    try {
      const result = await importTecWorkspace(importFile);
      setOperationToast({
        title: "Workspace importado",
        message: `${result.records} registros. Recargando la vista...`,
        status: "success",
      });
      window.setTimeout(() => window.location.reload(), 900);
    } catch (reason) {
      const message =
        reason instanceof Error ? reason.message : "No se pudo importar";
      setError(message);
      setOperationToast({
        title: "Error al importar",
        message,
        status: "error",
      });
    } finally {
      setWorkspaceBusy(null);
    }
  }
  async function openUrls() {
    setConfirm(null);
    setOpeningUrls(true);
    try {
      const result = await openTecUrls([...selected].map(Number));
      setNotice(
        `${result.opened} URLs abiertas${result.errors.length ? `; ${result.errors.length} errores` : ""}`,
      );
    } catch (reason) {
      setError(
        reason instanceof Error
          ? reason.message
          : "No se pudieron abrir las URLs",
      );
    } finally {
      setOpeningUrls(false);
    }
  }
  async function generateExcel() {
    setOperationToast({
      title: "Generando Excel",
      message: "Exportando pedidos e histórico desde H2...",
      status: "running",
    });
    try {
      await openTec("file");
      setOperationToast({
        title: "Excel generado",
        message: "Guardado en result/cuadre-tec/excel y abierto correctamente.",
        status: "success",
      });
    } catch (reason) {
      const message =
        reason instanceof Error
          ? reason.message
          : "No se pudo generar el Excel";
      setError(message);
      setOperationToast({
        title: "Error al generar Excel",
        message,
        status: "error",
      });
    }
  }
  const active = execution && ["PENDING", "RUNNING"].includes(execution.status);
  return (
    <main className="tec-page">
      <nav className="topbar">
        <a className="brand" href="/home">
          SOS / AUTOMATISMO
        </a>
        <div className="nav-meta">
          <span>CUADRES / TEC PEDIDOS</span>
          <a href="/home">← HOME</a>
        </div>
      </nav>
      <header className="tec-header">
        <div>
          <span className="eyebrow">DataGravity / TEC</span>
          <h1>
            Cuadre TEC
            <br />
            Pedidos.
          </h1>
        </div>
        <div className="tec-control-panel">
          <section className="tec-action-group" aria-label="Gestión de datos">
            <span className="tec-action-label">01 / DATOS</span>
            <div className="tec-action-buttons">
              <button disabled={!!active} onClick={() => setConfirm("execute")}>
                {active ? "EN CURSO" : "RECARGAR DATOS"}
              </button>
              <button
                className="secondary"
                onClick={() => void generateExcel()}
              >
                GENERAR EXCEL
              </button>
              <button
                className="secondary"
                onClick={() => void openTec("folder")}
              >
                CARPETA RESULTADOS
              </button>
            </div>
          </section>
          <section
            className="tec-action-group workspace-group"
            aria-label="Traspaso de workspace"
          >
            <div className="tec-action-heading">
              <span className="tec-action-label">02 / TRASPASO</span>
              <small>Continuidad entre compañeros</small>
            </div>
            <div className="tec-action-buttons">
              <button
                className="secondary"
                disabled={workspaceBusy !== null}
                onClick={() => void exportWorkspace()}
              >
                {workspaceBusy === "export"
                  ? "EXPORTANDO..."
                  : "EXPORTAR ESTADO"}
              </button>
              <label
                className={`workspace-file-picker${importFile ? " has-file" : ""}`}
              >
                <span>{importFile ? importFile.name : "SELECCIONAR ZIP"}</span>
                <input
                  aria-label="Importar workspace"
                  type="file"
                  accept=".zip"
                  onChange={(event) =>
                    setImportFile(event.target.files?.[0] ?? null)
                  }
                />
              </label>
              <button
                disabled={!importFile || workspaceBusy !== null}
                onClick={() =>
                  window.confirm(
                    "La importación reemplazará el workspace actual y creará un backup. ¿Continuar?",
                  ) && void importWorkspace()
                }
              >
                {workspaceBusy === "import"
                  ? "IMPORTANDO..."
                  : "IMPORTAR ESTADO"}
              </button>
              <button
                className="secondary compact"
                onClick={() => void openTecWorkspaceFolder()}
              >
                ABRIR CARPETA
              </button>
            </div>
          </section>
        </div>
      </header>
      {error && (
        <div className="error-banner" role="alert">
          {error}
        </div>
      )}
      {notice && (
        <div className="tec-notice" role="status">
          {notice}
        </div>
      )}
      {operationToast && (
        <aside
          className={`operation-toast operation-${operationToast.status}`}
          role="status"
        >
          <div className="operation-toast-heading">
            <span>{operationToast.title}</span>
            {operationToast.status !== "running" && (
              <button
                aria-label="Cerrar progreso"
                onClick={() => setOperationToast(null)}
              >
                ×
              </button>
            )}
          </div>
          <p>{operationToast.message}</p>
          <div className="operation-toast-track">
            <i
              className={
                operationToast.status === "running" ? "is-running" : ""
              }
            />
          </div>
        </aside>
      )}
      {data && (
        <>
          <section className="tec-kpis">
            <div>
              <span>TOTAL</span>
              <b>{data.summary.total}</b>
            </div>
            <div>
              <span>OK</span>
              <b>{data.summary.ok}</b>
            </div>
            <div>
              <span>DESCUADRADOS</span>
              <b>{data.summary.mismatched}</b>
            </div>
            <div>
              <span>CASOS</span>
              <b>{Object.keys(data.summary.cases).length}</b>
            </div>
          </section>
          <section className="tec-filters">
            <input
              aria-label="Buscar"
              placeholder="Pedido, grupo, tracking, comentario…"
              value={search}
              onChange={(e) => setSearch(e.target.value)}
            />
            {(["store", "status", "caseName", "priority"] as const).map(
              (key) => (
                <select
                  key={key}
                  aria-label={key}
                  value={filters[key]}
                  onChange={(e) => {
                    setFilters((value) => ({
                      ...value,
                      [key]: e.target.value,
                    }));
                    setPage(0);
                  }}
                >
                  <option value="">
                    {key === "caseName" ? "Todos los casos" : `Todos: ${key}`}
                  </option>
                  {(key === "store"
                    ? data.options.stores
                    : key === "status"
                      ? data.options.statuses
                      : key === "caseName"
                        ? data.options.cases
                        : data.options.priorities
                  ).map((value) => (
                    <option key={value}>{value}</option>
                  ))}
                </select>
              ),
            )}
            <button
              className="secondary"
              onClick={() => {
                setSearch("");
                setFilters(emptyFilters);
                setPage(0);
              }}
            >
              Limpiar
            </button>
          </section>
          <div className="tec-toolbar">
            <span>
              {selected.size} seleccionados / {data.filteredTotal} resultados
            </span>
            <input
              aria-label="Comentario masivo"
              placeholder="Comentario para seleccionados"
              onBlur={(e) => {
                if (e.target.value)
                  setChanges((value) => {
                    const next = { ...value };
                    selected.forEach((id) => (next[id] = e.target.value));
                    return next;
                  });
              }}
            />
            <button
              disabled={!Object.keys(changes).length}
              onClick={() => void save()}
            >
              Guardar {Object.keys(changes).length} cambios
            </button>
            <button
              disabled={!selected.size || selected.size > 25}
              onClick={() => setConfirm("urls")}
            >
              Abrir URLs
            </button>
          </div>
          <div className="tec-table-wrap">
            <table className="tec-table">
              <thead>
                <tr>
                  {[
                    "",
                    "ORDER ID",
                    "COMENTARIO",
                    "ESTADO",
                    "CASO",
                    "TRACKING",
                    "TIENDA",
                    "PLACED AT",
                    "WINDOW END",
                    "GROUP ORDER",
                    "TRACKING Nº",
                    "IN DROP OFF",
                    "COLLECTED",
                    "IN DROP POINT",
                    "DELIVERED",
                    "CANCEL",
                    "URL",
                  ].map((value) => (
                    <th key={value}>{value}</th>
                  ))}
                </tr>
              </thead>
              <tbody>
                {data.items.map((row) => (
                  <tr key={row.recordId} className={caseColor(row.caso)}>
                    <td>
                      <input
                        aria-label={`Seleccionar ${row.orderId} (${row.recordId})`}
                        type="checkbox"
                        checked={selected.has(String(row.recordId))}
                        onChange={() =>
                          setSelected((value) => {
                            const next = new Set(value);
                            const id = String(row.recordId);
                            next.has(id) ? next.delete(id) : next.add(id);
                            return next;
                          })
                        }
                      />
                    </td>
                    <td>{row.orderId}</td>
                    <td>
                      <input
                        aria-label={`Comentario ${row.orderId} (${row.recordId})`}
                        value={changes[row.recordId] ?? row.comentario}
                        onChange={(e) =>
                          setChanges((value) => ({
                            ...value,
                            [row.recordId]: e.target.value,
                          }))
                        }
                      />
                    </td>
                    <td>{row.orderStatus}</td>
                    <td>{row.caso}</td>
                    <td>{row.tracking}</td>
                    <td>{row.storeName}</td>
                    <td>{row.placedAt}</td>
                    <td>{row.windowEnd}</td>
                    <td>{row.groupOrderId}</td>
                    <td>{row.trackingNumber}</td>
                    <td>{row.inDropOff}</td>
                    <td>{row.collected}</td>
                    <td>{row.inDropPoint}</td>
                    <td>{row.delivered}</td>
                    <td>{row.cancelType}</td>
                    <td>
                      {/^https?:\/\//i.test(row.url) && (
                        <a
                          href={row.url}
                          target="_blank"
                          rel="noopener noreferrer"
                        >
                          Abrir ↗
                        </a>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          <div className="tec-pagination">
            <button
              className="secondary"
              disabled={page === 0}
              onClick={() => setPage((value) => value - 1)}
            >
              Anterior
            </button>
            <label className="tec-page-selector">
              <span>Página</span>
              <input
                aria-label="Página actual"
                type="number"
                min={1}
                max={totalPages}
                value={pageInput}
                onChange={(event) => setPageInput(event.target.value)}
                onBlur={applyPageInput}
                onKeyDown={(event) => {
                  if (event.key === "Enter") {
                    applyPageInput();
                    event.currentTarget.blur();
                  }
                }}
              />
              <span>/ {totalPages}</span>
            </label>
            <button
              className="secondary"
              disabled={page + 1 >= totalPages}
              onClick={() => setPage((value) => value + 1)}
            >
              Siguiente
            </button>
          </div>
        </>
      )}
      <ConfirmDialog
        open={confirm === "execute"}
        eyebrow="DataGravity"
        title="¿Recargar Cuadre TEC?"
        description="Se descargarán todas las páginas, se reconciliarán en H2 conservando comentarios e histórico y después se exportará el XLSX."
        confirmLabel="Ejecutar"
        onCancel={() => setConfirm(null)}
        onConfirm={() => void execute()}
      />
      <ConfirmDialog
        open={confirm === "urls"}
        eyebrow="Apertura secuencial"
        title={`¿Abrir ${selected.size} URLs?`}
        description="El backend abrirá hasta 25 URLs válidas de forma secuencial."
        confirmLabel="Abrir URLs"
        onCancel={() => setConfirm(null)}
        onConfirm={() => void openUrls()}
      />
      {execution && (
        <div className="progress-backdrop">
          <section
            className="progress-dialog"
            role="dialog"
            aria-label="Progreso Cuadre TEC"
          >
            <div className="confirm-dialog-topline">
              <span>{execution.stage}</span>
              <span>{execution.percent ?? "···"}%</span>
            </div>
            <div className="progress-dialog-content">
              <h2>
                {execution.status === "COMPLETED"
                  ? "Cuadre completado"
                  : execution.status === "FAILED"
                    ? "La tarea ha fallado"
                    : "Descargando datos"}
              </h2>
              <div className="progress-track">
                <i style={{ width: `${execution.percent ?? 100}%` }} />
              </div>
              <p>{execution.message}</p>
            </div>
            {!["PENDING", "RUNNING"].includes(execution.status) && (
              <div className="confirm-dialog-actions">
                <button onClick={() => setExecution(null)}>Cerrar</button>
              </div>
            )}
          </section>
        </div>
      )}
      {openingUrls && (
        <div className="progress-backdrop">
          <section
            className="progress-dialog"
            role="dialog"
            aria-label="Apertura de URLs"
          >
            <div className="confirm-dialog-topline">
              <span>URLS TEC</span>
              <span>{selected.size} pedidos</span>
            </div>
            <div className="progress-dialog-content">
              <h2>Abriendo URLs</h2>
              <div className="progress-track">
                <i style={{ width: "100%" }} />
              </div>
              <p>La apertura se está realizando de forma secuencial.</p>
            </div>
          </section>
        </div>
      )}
    </main>
  );
}
